package app.regor.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;




@RestController
@RequestMapping("/api")
public class CommentController {
    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentResponse> add(AuthenticatedUser user, @PathVariable UUID postId,
                                               @RequestBody CreateCommentRequest request) {
        CommentResponse response = commentService.add(user.id(), postId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/posts/{postId}/comments")
    public List<CommentResponse> list(AuthenticatedUser user, @PathVariable UUID postId,
                                      @RequestParam(required = false) Integer limit,
                                      @RequestParam(required = false) Integer offset) {
        return commentService.list(user.id(), postId,
                Validation.clampLimit(limit, 50, 100), Validation.clampOffset(offset));
    }

    @DeleteMapping("/comments/{id}")
    public ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID id) {
        commentService.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
