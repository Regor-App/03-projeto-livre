package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;
import app.regor.backend.ApiExceptions.ServiceUnavailableException;
import app.regor.backend.ApiExceptions.ApiException;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.JsonNode;






@Service
public class MediaService {
    private static final Logger LOG = LoggerFactory.getLogger(MediaService.class);
    private static final long MAX_BYTES = 50L * 1024L * 1024L;
    private static final int SIGN_SECONDS = 3600;
    private static final long CACHE_SECONDS = 3000;
    private static final int CACHE_LIMIT = 20000;
    private static final int REMOVE_BATCH = 500;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/gif", "gif",
            "video/mp4", "mp4",
            "video/webm", "webm",
            "video/quicktime", "mov"
    );

    private record CachedUrl(String url, Instant expiresAt) {}

    private final SupabaseGateway supabase;
    private final Map<String, CachedUrl> urlCache = new ConcurrentHashMap<>();

    public MediaService(SupabaseGateway supabase) {
        this.supabase = supabase;
    }

    public UploadResponse upload(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("File is too large");
        }
        String contentType = file.getContentType();
        String extension = null;
        if (contentType != null) {
            contentType = contentType.toLowerCase(Locale.ROOT);
            extension = EXTENSIONS.get(contentType);
        }
        if (extension == null) {
            throw new BadRequestException("Unsupported media type");
        }

        MediaKind kind = MediaKind.IMAGE;
        if (contentType.startsWith("video/")) {
            kind = MediaKind.VIDEO;
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new BadRequestException("Could not read the file");
        }

        String path = userId + "/" + UUID.randomUUID() + "." + extension;
        HttpRequest request = supabase.secret("/storage/v1/object/" + supabase.getConfig().getBucket() + "/" + path)
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        HttpResponse<String> response = supabase.send(request);
        if (response.statusCode() != 200) {
            LOG.warn("Storage upload failed with status {}", response.statusCode());
            throw new ServiceUnavailableException("Upload failed");
        }
        return new UploadResponse(path, kind, signOne(path));
    }

    public void assertOwnedPath(UUID userId, String path) {
        if (path == null || path.isBlank() || path.contains("..") || !path.startsWith(userId + "/")) {
            throw new BadRequestException("Invalid media path");
        }
    }

    public String signOne(String path) {
        if (path == null) {
            return null;
        }
        return signAll(List.of(path)).get(path);
    }

    public Map<String, String> signAll(Collection<String> paths) {
        Map<String, String> result = new HashMap<>();
        List<String> missing = new ArrayList<>();
        Instant now = Instant.now();
        Set<String> unique = new LinkedHashSet<>(paths);
        for (String path : unique) {
            if (path == null) {
                continue;
            }
            CachedUrl cached = urlCache.get(path);
            if (cached != null && cached.expiresAt().isAfter(now)) {
                result.put(path, cached.url());
            } else {
                missing.add(path);
            }
        }
        if (!missing.isEmpty()) {
            fetchSignedUrls(missing, result, now);
        }
        return result;
    }

    public void removeAll(Collection<String> paths) {
        Set<String> unique = new LinkedHashSet<>();
        for (String path : paths) {
            if (path != null) {
                unique.add(path);
            }
        }
        List<String> all = new ArrayList<>(unique);
        for (int start = 0; start < all.size(); start += REMOVE_BATCH) {
            int end = Math.min(start + REMOVE_BATCH, all.size());
            removeBatch(all.subList(start, end));
        }
    }

    private void removeBatch(List<String> batch) {
        String body = supabase.toJson(Map.of("prefixes", batch));
        HttpRequest request = supabase.secret("/storage/v1/object/" + supabase.getConfig().getBucket())
                .header("Content-Type", "application/json")
                .method("DELETE", HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = supabase.send(request);
            if (response.statusCode() != 200) {
                LOG.warn("Storage removal failed with status {}", response.statusCode());
            }
        } catch (ApiException exception) {
            LOG.warn("Storage removal failed: {}", exception.getMessage());
        }
        for (String path : batch) {
            urlCache.remove(path);
        }
    }

    private void fetchSignedUrls(List<String> missing, Map<String, String> result, Instant now) {
        String body = supabase.toJson(Map.of("expiresIn", SIGN_SECONDS, "paths", missing));
        HttpRequest request = supabase.secret("/storage/v1/object/sign/" + supabase.getConfig().getBucket())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response;
        try {
            response = supabase.send(request);
        } catch (ApiException exception) {
            LOG.warn("Signing media failed: {}", exception.getMessage());
            return;
        }
        if (response.statusCode() != 200) {
            LOG.warn("Signing media failed with status {}", response.statusCode());
            return;
        }
        if (urlCache.size() >= CACHE_LIMIT) {
            urlCache.clear();
        }
        JsonNode root = supabase.parse(response.body());
        for (JsonNode item : root) {
            String path = item.path("path").asText("");
            String signed = item.path("signedURL").asText("");
            if (path.isEmpty() || signed.isEmpty()) {
                continue;
            }
            String url = buildUrl(signed);
            result.put(path, url);
            urlCache.put(path, new CachedUrl(url, now.plusSeconds(CACHE_SECONDS)));
        }
    }

    private String buildUrl(String signed) {
        String base = supabase.getConfig().getUrl();
        if (signed.startsWith("/storage/v1")) {
            return base + signed;
        }
        return base + "/storage/v1" + signed;
    }
}
