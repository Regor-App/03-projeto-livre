package app.regor.backend;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;




@RestController
@RequestMapping("/api")
public class PostController {
    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @PostMapping("/posts")
    public ResponseEntity<PostResponse> create(AuthenticatedUser user, @RequestBody CreatePostRequest request) {
        PostResponse response = postService.create(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/posts/{id}")
    public PostResponse get(AuthenticatedUser user, @PathVariable UUID id) {
        return postService.getPost(user.id(), id);
    }

    @PatchMapping("/posts/{id}")
    public PostResponse update(AuthenticatedUser user, @PathVariable UUID id, @RequestBody UpdatePostRequest request) {
        return postService.update(user.id(), id, request);
    }

    @DeleteMapping("/posts/{id}")
    public ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID id) {
        postService.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/posts/{id}/impressions")
    public ResponseEntity<Void> impression(AuthenticatedUser user, @PathVariable UUID id) {
        postService.recordImpression(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/feed")
    public List<PostResponse> feed(AuthenticatedUser user,
                                   @RequestParam(required = false) Instant before,
                                   @RequestParam(required = false) Integer limit) {
        return postService.feed(user.id(), before, Validation.clampLimit(limit, 20, 50));
    }

    @GetMapping("/profiles/{id}/posts")
    public List<PostResponse> byUser(AuthenticatedUser user, @PathVariable UUID id,
                                     @RequestParam(required = false) Instant before,
                                     @RequestParam(required = false) Integer limit) {
        return postService.listByUser(user.id(), id, before, Validation.clampLimit(limit, 20, 50));
    }
}
