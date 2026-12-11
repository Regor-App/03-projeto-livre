package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;
import app.regor.backend.ApiExceptions.NotFoundException;
import app.regor.backend.ApiExceptions.ConflictException;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;







@Service
public class FollowService {
    private static final String COLUMNS = "p.id, p.username, p.display_name, p.bio, p.avatar_path";

    private final JdbcTemplate jdbc;
    private final ProfileService profileService;

    public FollowService(JdbcTemplate jdbc, ProfileService profileService) {
        this.jdbc = jdbc;
        this.profileService = profileService;
    }

    public FollowResponse follow(UUID followerId, UUID targetId) {
        if (followerId.equals(targetId)) {
            throw new BadRequestException("You cannot follow yourself");
        }
        List<Boolean> privacy = jdbc.queryForList("SELECT is_private FROM profiles WHERE id = ?", Boolean.class, targetId);
        if (privacy.isEmpty()) {
            throw new NotFoundException("Profile not found");
        }
        FollowStatus status = FollowStatus.ACCEPTED;
        if (Boolean.TRUE.equals(privacy.get(0))) {
            status = FollowStatus.PENDING;
        }
        String sql = "INSERT INTO follows (follower_id, following_id, status) VALUES (?, ?, ?) ON CONFLICT DO NOTHING";
        int inserted = jdbc.update(sql, followerId, targetId, status.getValue());
        if (inserted == 0) {
            throw new ConflictException("A follow relationship already exists");
        }
        return new FollowResponse(targetId, status.getValue());
    }

    public void unfollow(UUID followerId, UUID targetId) {
        jdbc.update("DELETE FROM follows WHERE follower_id = ? AND following_id = ?", followerId, targetId);
    }

    public void removeFollower(UUID userId, UUID followerId) {
        jdbc.update("DELETE FROM follows WHERE follower_id = ? AND following_id = ?", followerId, userId);
    }

    public List<ProfileSummary> pendingRequests(UUID userId, int limit, int offset) {
        String sql = "SELECT " + COLUMNS + " FROM follows f JOIN profiles p ON p.id = f.follower_id "
                + "WHERE f.following_id = ? AND f.status = 'pending' ORDER BY f.created_at DESC LIMIT ? OFFSET ?";
        return profileService.querySummaries(sql, userId, limit, offset);
    }

    public void respond(UUID userId, UUID followerId, FollowStatus decision) {
        String sql = "UPDATE follows SET status = ? WHERE following_id = ? AND follower_id = ? AND status = 'pending'";
        int updated = jdbc.update(sql, decision.getValue(), userId, followerId);
        if (updated == 0) {
            throw new NotFoundException("Follow request not found");
        }
    }

    public List<ProfileSummary> followers(UUID viewerId, UUID targetId, int limit, int offset) {
        profileService.assertCanViewContent(viewerId, targetId);
        String sql = "SELECT " + COLUMNS + " FROM follows f JOIN profiles p ON p.id = f.follower_id "
                + "WHERE f.following_id = ? AND f.status = 'accepted' ORDER BY f.created_at DESC LIMIT ? OFFSET ?";
        return profileService.querySummaries(sql, targetId, limit, offset);
    }

    public List<ProfileSummary> following(UUID viewerId, UUID targetId, int limit, int offset) {
        profileService.assertCanViewContent(viewerId, targetId);
        String sql = "SELECT " + COLUMNS + " FROM follows f JOIN profiles p ON p.id = f.following_id "
                + "WHERE f.follower_id = ? AND f.status = 'accepted' ORDER BY f.created_at DESC LIMIT ? OFFSET ?";
        return profileService.querySummaries(sql, targetId, limit, offset);
    }
}
