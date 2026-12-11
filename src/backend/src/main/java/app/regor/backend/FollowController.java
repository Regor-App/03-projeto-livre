package app.regor.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;





@RestController
@RequestMapping("/api")
public class FollowController {
    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @PostMapping("/follows/{userId}")
    public ResponseEntity<FollowResponse> follow(AuthenticatedUser user, @PathVariable UUID userId) {
        FollowResponse response = followService.follow(user.id(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/follows/{userId}")
    public ResponseEntity<Void> unfollow(AuthenticatedUser user, @PathVariable UUID userId) {
        followService.unfollow(user.id(), userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/followers/{followerId}")
    public ResponseEntity<Void> removeFollower(AuthenticatedUser user, @PathVariable UUID followerId) {
        followService.removeFollower(user.id(), followerId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/follows/requests")
    public List<ProfileSummary> requests(AuthenticatedUser user,
                                         @RequestParam(required = false) Integer limit,
                                         @RequestParam(required = false) Integer offset) {
        return followService.pendingRequests(user.id(),
                Validation.clampLimit(limit, 50, 100), Validation.clampOffset(offset));
    }

    @PostMapping("/follows/requests/{followerId}/accept")
    public ResponseEntity<Void> accept(AuthenticatedUser user, @PathVariable UUID followerId) {
        followService.respond(user.id(), followerId, FollowStatus.ACCEPTED);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/follows/requests/{followerId}/reject")
    public ResponseEntity<Void> reject(AuthenticatedUser user, @PathVariable UUID followerId) {
        followService.respond(user.id(), followerId, FollowStatus.REJECTED);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/profiles/{id}/followers")
    public List<ProfileSummary> followers(AuthenticatedUser user, @PathVariable UUID id,
                                          @RequestParam(required = false) Integer limit,
                                          @RequestParam(required = false) Integer offset) {
        return followService.followers(user.id(), id,
                Validation.clampLimit(limit, 50, 100), Validation.clampOffset(offset));
    }

    @GetMapping("/profiles/{id}/following")
    public List<ProfileSummary> following(AuthenticatedUser user, @PathVariable UUID id,
                                          @RequestParam(required = false) Integer limit,
                                          @RequestParam(required = false) Integer offset) {
        return followService.following(user.id(), id,
                Validation.clampLimit(limit, 50, 100), Validation.clampOffset(offset));
    }
}
