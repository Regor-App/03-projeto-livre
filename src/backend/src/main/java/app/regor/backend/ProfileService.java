package app.regor.backend;

import app.regor.backend.ApiExceptions.NotFoundException;
import app.regor.backend.ApiExceptions.ConflictException;
import app.regor.backend.ApiExceptions.ForbiddenException;

import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;








@Service
public class ProfileService {
    private static final String SUMMARY_COLUMNS = "p.id, p.username, p.display_name, p.bio, p.avatar_path";

    private static final String PROFILE_SQL = "SELECT p.id, p.username, p.display_name, p.bio, p.avatar_path, "
            + "p.discoverable, p.is_private, p.created_at, "
            + "COALESCE(s.is_online, FALSE) AS is_online, "
            + "(SELECT COUNT(*) FROM follows f WHERE f.following_id = p.id AND f.status = 'accepted') AS follower_count, "
            + "(SELECT COUNT(*) FROM follows f WHERE f.follower_id = p.id AND f.status = 'accepted') AS following_count, "
            + "(SELECT COUNT(*) FROM posts po WHERE po.user_id = p.id) AS post_count, "
            + "(SELECT f.status FROM follows f WHERE f.follower_id = ? AND f.following_id = p.id) AS follow_status "
            + "FROM profiles p LEFT JOIN users_status s ON s.user_id = p.id WHERE p.id = ?";

    private static final String UPDATE_SQL = "UPDATE profiles SET "
            + "username = COALESCE(?, username), "
            + "display_name = COALESCE(?, display_name), "
            + "bio = COALESCE(?, bio), "
            + "avatar_path = COALESCE(?, avatar_path), "
            + "discoverable = COALESCE(?, discoverable), "
            + "is_private = COALESCE(?, is_private) "
            + "WHERE id = ?";

    private static final String SEARCH_SQL = "SELECT " + SUMMARY_COLUMNS + " FROM profiles p "
            + "WHERE p.discoverable = TRUE AND p.id <> ? "
            + "AND (p.display_name ILIKE ? ESCAPE '\\' OR p.username ILIKE ? ESCAPE '\\') "
            + "ORDER BY p.display_name LIMIT ?";

    private record SummaryRow(UUID id, String username, String displayName, String bio, String avatarPath) {}

    private record ProfileRow(
            UUID id,
            String username,
            String displayName,
            String bio,
            String avatarPath,
            boolean discoverable,
            boolean privateAccount,
            boolean online,
            long followerCount,
            long followingCount,
            long postCount,
            String followStatus,
            OffsetDateTime createdAt
    ) {}

    private static final RowMapper<SummaryRow> SUMMARY_MAPPER = (ResultSet rs, int rowNum) -> new SummaryRow(
            rs.getObject("id", UUID.class),
            rs.getString("username"),
            rs.getString("display_name"),
            rs.getString("bio"),
            rs.getString("avatar_path")
    );

    private static final RowMapper<ProfileRow> PROFILE_MAPPER = (ResultSet rs, int rowNum) -> new ProfileRow(
            rs.getObject("id", UUID.class),
            rs.getString("username"),
            rs.getString("display_name"),
            rs.getString("bio"),
            rs.getString("avatar_path"),
            rs.getBoolean("discoverable"),
            rs.getBoolean("is_private"),
            rs.getBoolean("is_online"),
            rs.getLong("follower_count"),
            rs.getLong("following_count"),
            rs.getLong("post_count"),
            rs.getString("follow_status"),
            rs.getObject("created_at", OffsetDateTime.class)
    );

    private final JdbcTemplate jdbc;
    private final MediaService mediaService;

    public ProfileService(JdbcTemplate jdbc, MediaService mediaService) {
        this.jdbc = jdbc;
        this.mediaService = mediaService;
    }

    public ProfileResponse getProfile(UUID viewerId, UUID targetId) {
        List<ProfileRow> rows = jdbc.query(PROFILE_SQL, PROFILE_MAPPER, viewerId, targetId);
        if (rows.isEmpty()) {
            throw new NotFoundException("Profile not found");
        }
        return toResponse(viewerId, rows.get(0));
    }

    public ProfileResponse getProfileByUsername(UUID viewerId, String username) {
        String normalized = Validation.optionalUsername(username);
        List<UUID> ids = jdbc.queryForList("SELECT id FROM profiles WHERE username = ?", UUID.class, normalized);
        if (ids.isEmpty()) {
            throw new NotFoundException("Profile not found");
        }
        return getProfile(viewerId, ids.get(0));
    }

    public ProfileResponse updateOwn(UUID userId, UpdateProfileRequest request) {
        String displayName = null;
        if (request.displayName() != null) {
            displayName = Validation.requireDisplayName(request.displayName());
        }
        String bio = Validation.optionalText(request.bio(), Validation.MAX_BIO, "Bio");
        String username = Validation.optionalUsername(request.username());
        String avatarPath = request.avatarPath();
        if (avatarPath != null) {
            mediaService.assertOwnedPath(userId, avatarPath);
        }

        int updated;
        try {
            updated = jdbc.update(UPDATE_SQL, username, displayName, bio, avatarPath,
                    request.discoverable(), request.privateAccount(), userId);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("Username is already taken");
        }
        if (updated == 0) {
            throw new NotFoundException("Profile not found");
        }
        return getProfile(userId, userId);
    }

    public List<ProfileSummary> search(UUID viewerId, String search, int limit) {
        String term = "";
        if (search != null) {
            term = search;
        }
        String pattern = SqlSupport.likePattern(term);
        List<SummaryRow> rows = jdbc.query(SEARCH_SQL, SUMMARY_MAPPER, viewerId, pattern, pattern, limit);
        return toSummaries(rows);
    }

    public List<ProfileSummary> querySummaries(String sql, Object... args) {
        List<SummaryRow> rows = jdbc.query(sql, SUMMARY_MAPPER, args);
        return toSummaries(rows);
    }

    public Map<UUID, ProfileSummary> summariesByIds(Collection<UUID> ids) {
        Map<UUID, ProfileSummary> result = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        String sql = "SELECT " + SUMMARY_COLUMNS + " FROM profiles p WHERE p.id IN ("
                + SqlSupport.placeholders(ids.size()) + ")";
        List<ProfileSummary> summaries = querySummaries(sql, ids.toArray());
        for (ProfileSummary summary : summaries) {
            result.put(summary.id(), summary);
        }
        return result;
    }

    public boolean canViewContent(UUID viewerId, UUID ownerId) {
        if (viewerId.equals(ownerId)) {
            return true;
        }
        String sql = "SELECT (NOT p.is_private) OR EXISTS ("
                + "SELECT 1 FROM follows f WHERE f.follower_id = ? AND f.following_id = p.id AND f.status = 'accepted') "
                + "FROM profiles p WHERE p.id = ?";
        List<Boolean> rows = jdbc.queryForList(sql, Boolean.class, viewerId, ownerId);
        if (rows.isEmpty()) {
            throw new NotFoundException("Profile not found");
        }
        return Boolean.TRUE.equals(rows.get(0));
    }

    public void assertCanViewContent(UUID viewerId, UUID ownerId) {
        if (!canViewContent(viewerId, ownerId)) {
            throw new ForbiddenException("This account is private");
        }
    }

    private ProfileResponse toResponse(UUID viewerId, ProfileRow row) {
        String avatarUrl = mediaService.signOne(row.avatarPath());
        return new ProfileResponse(
                row.id(),
                row.username(),
                row.displayName(),
                row.bio(),
                avatarUrl,
                row.discoverable(),
                row.privateAccount(),
                row.online(),
                row.followerCount(),
                row.followingCount(),
                row.postCount(),
                relationshipOf(viewerId, row.id(), row.followStatus()),
                row.createdAt()
        );
    }

    private String relationshipOf(UUID viewerId, UUID targetId, String followStatus) {
        if (viewerId.equals(targetId)) {
            return "self";
        }
        if (followStatus == null) {
            return "none";
        }
        return followStatus;
    }

    private List<ProfileSummary> toSummaries(List<SummaryRow> rows) {
        Set<String> avatarPaths = new HashSet<>();
        for (SummaryRow row : rows) {
            if (row.avatarPath() != null) {
                avatarPaths.add(row.avatarPath());
            }
        }
        Map<String, String> urls = mediaService.signAll(avatarPaths);
        List<ProfileSummary> summaries = new ArrayList<>();
        for (SummaryRow row : rows) {
            String url = null;
            if (row.avatarPath() != null) {
                url = urls.get(row.avatarPath());
            }
            summaries.add(new ProfileSummary(row.id(), row.username(), row.displayName(), row.bio(), url));
        }
        return summaries;
    }
}
