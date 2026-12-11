package app.regor.backend;

import app.regor.backend.ApiExceptions.NotFoundException;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;





@Service
public class LikeService {
    private final JdbcTemplate jdbc;
    private final PostService postService;
    private final StoryService storyService;

    public LikeService(JdbcTemplate jdbc, PostService postService, StoryService storyService) {
        this.jdbc = jdbc;
        this.postService = postService;
        this.storyService = storyService;
    }

    public LikeResponse like(UUID userId, String type, UUID targetId) {
        LikeTarget target = LikeTarget.fromValue(type);
        assertViewable(userId, target, targetId);
        jdbc.update(
                "INSERT INTO likes (user_id, target_type, target_id) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                userId, target.getValue(), targetId);
        return summary(userId, target, targetId);
    }

    public LikeResponse unlike(UUID userId, String type, UUID targetId) {
        LikeTarget target = LikeTarget.fromValue(type);
        jdbc.update(
                "DELETE FROM likes WHERE user_id = ? AND target_type = ? AND target_id = ?",
                userId, target.getValue(), targetId);
        return summary(userId, target, targetId);
    }

    private void assertViewable(UUID userId, LikeTarget target, UUID targetId) {
        switch (target) {
            case POST -> postService.assertViewable(userId, targetId);
            case STORY -> storyService.assertViewable(userId, targetId);
            case COMMENT -> assertCommentViewable(userId, targetId);
        }
    }

    private void assertCommentViewable(UUID userId, UUID commentId) {
        List<UUID> posts = jdbc.queryForList("SELECT post_id FROM comments WHERE id = ?", UUID.class, commentId);
        if (posts.isEmpty()) {
            throw new NotFoundException("Comment not found");
        }
        postService.assertViewable(userId, posts.get(0));
    }

    private LikeResponse summary(UUID userId, LikeTarget target, UUID targetId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM likes WHERE target_type = ? AND target_id = ?",
                Long.class, target.getValue(), targetId);
        Boolean liked = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM likes WHERE user_id = ? AND target_type = ? AND target_id = ?)",
                Boolean.class, userId, target.getValue(), targetId);
        return new LikeResponse(count, Boolean.TRUE.equals(liked));
    }
}
