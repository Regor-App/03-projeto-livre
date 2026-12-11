package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;
import app.regor.backend.ApiExceptions.NotFoundException;

import java.sql.ResultSet;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;










@Service
public class PostService {
    private static final int MAX_MEDIA = 10;

    private static final String SELECT_POSTS = "SELECT p.id, p.user_id, p.description, p.created_at, p.updated_at, p.impressions, "
            + "(SELECT COUNT(*) FROM likes l WHERE l.target_type = 'post' AND l.target_id = p.id) AS like_count, "
            + "(SELECT COUNT(*) FROM comments c WHERE c.post_id = p.id) AS comment_count, "
            + "EXISTS (SELECT 1 FROM likes l WHERE l.target_type = 'post' AND l.target_id = p.id AND l.user_id = ?) AS liked_by_me "
            + "FROM posts p ";

    private record PostRow(Post post, long likeCount, long commentCount, boolean likedByMe) {}

    private static final RowMapper<PostRow> POST_ROW_MAPPER = (ResultSet rs, int rowNum) -> new PostRow(
            new Post(
                    rs.getObject("id", UUID.class),
                    rs.getObject("user_id", UUID.class),
                    rs.getString("description"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class),
                    rs.getLong("impressions")
            ),
            rs.getLong("like_count"),
            rs.getLong("comment_count"),
            rs.getBoolean("liked_by_me")
    );

    private final JdbcTemplate jdbc;
    private final PostMediaRepository mediaRepository;
    private final ProfileService profileService;
    private final MediaService mediaService;

    public PostService(JdbcTemplate jdbc, PostMediaRepository mediaRepository,
                       ProfileService profileService, MediaService mediaService) {
        this.jdbc = jdbc;
        this.mediaRepository = mediaRepository;
        this.profileService = profileService;
        this.mediaService = mediaService;
    }

    @Transactional
    public PostResponse create(UUID userId, CreatePostRequest request) {
        String description = Validation.optionalText(request.description(), Validation.MAX_POST_DESCRIPTION, "Description");
        List<MediaInput> media = request.media();
        if (media == null) {
            media = List.of();
        }
        if (media.size() > MAX_MEDIA) {
            throw new BadRequestException("A post can have at most " + MAX_MEDIA + " media files");
        }
        for (MediaInput input : media) {
            if (input == null || input.mediaType() == null) {
                throw new BadRequestException("Media type is required");
            }
            mediaService.assertOwnedPath(userId, input.mediaPath());
        }
        boolean hasText = description != null && !description.isBlank();
        if (!hasText && media.isEmpty()) {
            throw new BadRequestException("A post needs text or media");
        }

        UUID postId = jdbc.queryForObject(
                "INSERT INTO posts (user_id, description) VALUES (?, ?) RETURNING id", UUID.class, userId, description);
        mediaRepository.insertAll(postId, media);
        return getPost(userId, postId);
    }

    public PostResponse getPost(UUID viewerId, UUID postId) {
        List<PostResponse> posts = query(viewerId, "WHERE p.id = ?", postId);
        if (posts.isEmpty()) {
            throw new NotFoundException("Post not found");
        }
        PostResponse response = posts.get(0);
        profileService.assertCanViewContent(viewerId, response.post().userId());
        return response;
    }

    public PostResponse update(UUID userId, UUID postId, UpdatePostRequest request) {
        String description = Validation.optionalText(request.newDescription(), Validation.MAX_POST_DESCRIPTION, "Description");
        int updated = jdbc.update(
                "UPDATE posts SET description = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND user_id = ?",
                description, postId, userId);
        if (updated == 0) {
            throw new NotFoundException("Post not found");
        }
        return getPost(userId, postId);
    }

    public void delete(UUID userId, UUID postId) {
        String pathsSql = "SELECT pm.media_path FROM post_media pm JOIN posts p ON p.id = pm.post_id "
                + "WHERE p.id = ? AND p.user_id = ?";
        List<String> paths = jdbc.queryForList(pathsSql, String.class, postId, userId);
        int deleted = jdbc.update("DELETE FROM posts WHERE id = ? AND user_id = ?", postId, userId);
        if (deleted == 0) {
            throw new NotFoundException("Post not found");
        }
        mediaService.removeAll(paths);
    }

    public List<PostResponse> feed(UUID viewerId, Instant before, int limit) {
        String tail = "WHERE (p.user_id = ? OR p.user_id IN "
                + "(SELECT f.following_id FROM follows f WHERE f.follower_id = ? AND f.status = 'accepted')) "
                + "AND p.created_at < ? ORDER BY p.created_at DESC LIMIT ?";
        return query(viewerId, tail, viewerId, viewerId, SqlSupport.cursor(before), limit);
    }

    public List<PostResponse> listByUser(UUID viewerId, UUID targetId, Instant before, int limit) {
        profileService.assertCanViewContent(viewerId, targetId);
        String tail = "WHERE p.user_id = ? AND p.created_at < ? ORDER BY p.created_at DESC LIMIT ?";
        return query(viewerId, tail, targetId, SqlSupport.cursor(before), limit);
    }

    public void recordImpression(UUID viewerId, UUID postId) {
        jdbc.update("UPDATE posts SET impressions = impressions + 1 WHERE id = ? AND user_id <> ?", postId, viewerId);
    }

    public void assertViewable(UUID viewerId, UUID postId) {
        List<UUID> owners = jdbc.queryForList("SELECT user_id FROM posts WHERE id = ?", UUID.class, postId);
        if (owners.isEmpty()) {
            throw new NotFoundException("Post not found");
        }
        profileService.assertCanViewContent(viewerId, owners.get(0));
    }

    private List<PostResponse> query(UUID viewerId, String tail, Object... args) {
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        params.addAll(Arrays.asList(args));
        List<PostRow> rows = jdbc.query(SELECT_POSTS + tail, POST_ROW_MAPPER, params.toArray());
        return assemble(rows);
    }

    private List<PostResponse> assemble(List<PostRow> rows) {
        List<PostResponse> responses = new ArrayList<>();
        if (rows.isEmpty()) {
            return responses;
        }

        Set<UUID> postIds = new LinkedHashSet<>();
        Set<UUID> authorIds = new LinkedHashSet<>();
        for (PostRow row : rows) {
            postIds.add(row.post().id());
            authorIds.add(row.post().userId());
        }

        Map<UUID, List<PostMedia>> mediaByPost = mediaRepository.findByPostIds(postIds);
        Map<UUID, ProfileSummary> authors = profileService.summariesByIds(authorIds);

        Set<String> paths = new HashSet<>();
        for (List<PostMedia> list : mediaByPost.values()) {
            for (PostMedia media : list) {
                paths.add(media.mediaPath());
            }
        }
        Map<String, String> urls = mediaService.signAll(paths);

        for (PostRow row : rows) {
            List<PostMedia> signed = new ArrayList<>();
            List<PostMedia> original = mediaByPost.get(row.post().id());
            if (original != null) {
                for (PostMedia media : original) {
                    signed.add(media.withUrl(urls.get(media.mediaPath())));
                }
            }
            responses.add(new PostResponse(
                    row.post(),
                    authors.get(row.post().userId()),
                    signed,
                    row.likeCount(),
                    row.commentCount(),
                    row.likedByMe()
            ));
        }
        return responses;
    }
}
