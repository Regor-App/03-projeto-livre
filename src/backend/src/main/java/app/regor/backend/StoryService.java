package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;
import app.regor.backend.ApiExceptions.NotFoundException;
import app.regor.backend.ApiExceptions.ForbiddenException;

import java.sql.ResultSet;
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









@Service
public class StoryService {
    private static final long LIFETIME_HOURS = 24;

    private static final String SELECT_STORIES = "SELECT s.id, s.user_id, s.media_type, s.media_path, s.expires_at, s.created_at, "
            + "EXISTS (SELECT 1 FROM story_views v WHERE v.story_id = s.id AND v.user_id = ?) AS viewed_by_me, "
            + "(SELECT COUNT(*) FROM likes l WHERE l.target_type = 'story' AND l.target_id = s.id) AS like_count, "
            + "EXISTS (SELECT 1 FROM likes l WHERE l.target_type = 'story' AND l.target_id = s.id AND l.user_id = ?) AS liked_by_me "
            + "FROM stories s ";

    private record StoryRow(
            UUID id,
            UUID userId,
            MediaKind mediaType,
            String mediaPath,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            boolean viewedByMe,
            long likeCount,
            boolean likedByMe
    ) {}

    private static final RowMapper<StoryRow> STORY_MAPPER = (ResultSet rs, int rowNum) -> new StoryRow(
            rs.getObject("id", UUID.class),
            rs.getObject("user_id", UUID.class),
            MediaKind.fromValue(rs.getString("media_type")),
            rs.getString("media_path"),
            rs.getObject("expires_at", OffsetDateTime.class),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getBoolean("viewed_by_me"),
            rs.getLong("like_count"),
            rs.getBoolean("liked_by_me")
    );

    private final JdbcTemplate jdbc;
    private final ProfileService profileService;
    private final MediaService mediaService;

    public StoryService(JdbcTemplate jdbc, ProfileService profileService, MediaService mediaService) {
        this.jdbc = jdbc;
        this.profileService = profileService;
        this.mediaService = mediaService;
    }

    public StoryResponse create(UUID userId, CreateStoryRequest request) {
        if (request.mediaType() == null) {
            throw new BadRequestException("Media type is required");
        }
        mediaService.assertOwnedPath(userId, request.mediaPath());
        OffsetDateTime expiresAt = OffsetDateTime.now().plusHours(LIFETIME_HOURS);
        UUID storyId = jdbc.queryForObject(
                "INSERT INTO stories (user_id, media_type, media_path, expires_at) VALUES (?, ?, ?, ?) RETURNING id",
                UUID.class, userId, request.mediaType().getValue(), request.mediaPath(), expiresAt);
        List<StoryResponse> created = query(userId, "WHERE s.id = ?", storyId);
        return created.get(0);
    }

    public List<StoryResponse> feed(UUID viewerId) {
        String tail = "WHERE s.expires_at > CURRENT_TIMESTAMP AND (s.user_id = ? OR s.user_id IN "
                + "(SELECT f.following_id FROM follows f WHERE f.follower_id = ? AND f.status = 'accepted')) "
                + "ORDER BY s.created_at ASC";
        return query(viewerId, tail, viewerId, viewerId);
    }

    public List<StoryResponse> listByUser(UUID viewerId, UUID targetId) {
        profileService.assertCanViewContent(viewerId, targetId);
        String tail = "WHERE s.user_id = ? AND s.expires_at > CURRENT_TIMESTAMP ORDER BY s.created_at ASC";
        return query(viewerId, tail, targetId);
    }

    public void delete(UUID userId, UUID storyId) {
        List<String> paths = jdbc.queryForList(
                "SELECT media_path FROM stories WHERE id = ? AND user_id = ?", String.class, storyId, userId);
        int deleted = jdbc.update("DELETE FROM stories WHERE id = ? AND user_id = ?", storyId, userId);
        if (deleted == 0) {
            throw new NotFoundException("Story not found");
        }
        mediaService.removeAll(paths);
    }

    public void markViewed(UUID viewerId, UUID storyId) {
        UUID ownerId = assertViewableAndGetOwner(viewerId, storyId);
        if (ownerId.equals(viewerId)) {
            return;
        }
        jdbc.update("INSERT INTO story_views (story_id, user_id) VALUES (?, ?) ON CONFLICT DO NOTHING", storyId, viewerId);
    }

    public List<ProfileSummary> viewers(UUID userId, UUID storyId, int limit, int offset) {
        List<UUID> owners = jdbc.queryForList("SELECT user_id FROM stories WHERE id = ?", UUID.class, storyId);
        if (owners.isEmpty()) {
            throw new NotFoundException("Story not found");
        }
        if (!owners.get(0).equals(userId)) {
            throw new ForbiddenException("Only the author can see who viewed a story");
        }
        String sql = "SELECT p.id, p.username, p.display_name, p.bio, p.avatar_path FROM story_views v "
                + "JOIN profiles p ON p.id = v.user_id WHERE v.story_id = ? ORDER BY v.viewed_at DESC LIMIT ? OFFSET ?";
        return profileService.querySummaries(sql, storyId, limit, offset);
    }

    public void assertViewable(UUID viewerId, UUID storyId) {
        assertViewableAndGetOwner(viewerId, storyId);
    }

    private UUID assertViewableAndGetOwner(UUID viewerId, UUID storyId) {
        List<UUID> owners = jdbc.queryForList(
                "SELECT user_id FROM stories WHERE id = ? AND expires_at > CURRENT_TIMESTAMP", UUID.class, storyId);
        if (owners.isEmpty()) {
            throw new NotFoundException("Story not found");
        }
        UUID ownerId = owners.get(0);
        profileService.assertCanViewContent(viewerId, ownerId);
        return ownerId;
    }

    private List<StoryResponse> query(UUID viewerId, String tail, Object... args) {
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        params.add(viewerId);
        params.addAll(Arrays.asList(args));
        List<StoryRow> rows = jdbc.query(SELECT_STORIES + tail, STORY_MAPPER, params.toArray());

        Set<UUID> authorIds = new LinkedHashSet<>();
        Set<String> paths = new HashSet<>();
        for (StoryRow row : rows) {
            authorIds.add(row.userId());
            paths.add(row.mediaPath());
        }
        Map<UUID, ProfileSummary> authors = profileService.summariesByIds(authorIds);
        Map<String, String> urls = mediaService.signAll(paths);

        List<StoryResponse> responses = new ArrayList<>();
        for (StoryRow row : rows) {
            responses.add(new StoryResponse(
                    row.id(),
                    authors.get(row.userId()),
                    row.mediaType(),
                    urls.get(row.mediaPath()),
                    row.expiresAt(),
                    row.createdAt(),
                    row.viewedByMe(),
                    row.likeCount(),
                    row.likedByMe()
            ));
        }
        return responses;
    }
}
