package app.regor.backend;

import app.regor.backend.ApiExceptions.NotFoundException;

import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;







@Service
public class CommentService {
    private static final String SELECT_COMMENTS = "SELECT c.id, c.post_id, c.user_id, c.body, c.created_at, "
            + "(SELECT COUNT(*) FROM likes l WHERE l.target_type = 'comment' AND l.target_id = c.id) AS like_count, "
            + "EXISTS (SELECT 1 FROM likes l WHERE l.target_type = 'comment' AND l.target_id = c.id AND l.user_id = ?) AS liked_by_me "
            + "FROM comments c ";

    private record CommentRow(
            UUID id,
            UUID postId,
            UUID userId,
            String body,
            OffsetDateTime createdAt,
            long likeCount,
            boolean likedByMe
    ) {}

    private static final RowMapper<CommentRow> COMMENT_MAPPER = (ResultSet rs, int rowNum) -> new CommentRow(
            rs.getObject("id", UUID.class),
            rs.getObject("post_id", UUID.class),
            rs.getObject("user_id", UUID.class),
            rs.getString("body"),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getLong("like_count"),
            rs.getBoolean("liked_by_me")
    );

    private final JdbcTemplate jdbc;
    private final PostService postService;
    private final ProfileService profileService;

    public CommentService(JdbcTemplate jdbc, PostService postService, ProfileService profileService) {
        this.jdbc = jdbc;
        this.postService = postService;
        this.profileService = profileService;
    }

    public CommentResponse add(UUID userId, UUID postId, CreateCommentRequest request) {
        String body = Validation.requireText(request.body(), Validation.MAX_COMMENT, "Comment");
        postService.assertViewable(userId, postId);
        UUID commentId = jdbc.queryForObject(
                "INSERT INTO comments (post_id, user_id, body) VALUES (?, ?, ?) RETURNING id",
                UUID.class, postId, userId, body);
        List<CommentResponse> created = query(userId, "WHERE c.id = ?", commentId);
        return created.get(0);
    }

    public List<CommentResponse> list(UUID viewerId, UUID postId, int limit, int offset) {
        postService.assertViewable(viewerId, postId);
        return query(viewerId, "WHERE c.post_id = ? ORDER BY c.created_at ASC LIMIT ? OFFSET ?", postId, limit, offset);
    }

    public void delete(UUID userId, UUID commentId) {
        String sql = "DELETE FROM comments c USING posts p WHERE c.id = ? AND p.id = c.post_id "
                + "AND (c.user_id = ? OR p.user_id = ?)";
        int deleted = jdbc.update(sql, commentId, userId, userId);
        if (deleted == 0) {
            throw new NotFoundException("Comment not found");
        }
    }

    private List<CommentResponse> query(UUID viewerId, String tail, Object... args) {
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        params.addAll(Arrays.asList(args));
        List<CommentRow> rows = jdbc.query(SELECT_COMMENTS + tail, COMMENT_MAPPER, params.toArray());

        Set<UUID> authorIds = new LinkedHashSet<>();
        for (CommentRow row : rows) {
            authorIds.add(row.userId());
        }
        Map<UUID, ProfileSummary> authors = profileService.summariesByIds(authorIds);

        List<CommentResponse> responses = new ArrayList<>();
        for (CommentRow row : rows) {
            responses.add(new CommentResponse(
                    row.id(),
                    row.postId(),
                    authors.get(row.userId()),
                    row.body(),
                    row.createdAt(),
                    row.likeCount(),
                    row.likedByMe()
            ));
        }
        return responses;
    }
}
