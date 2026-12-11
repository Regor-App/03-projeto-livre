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
public class StoryController {
    private final StoryService storyService;

    public StoryController(StoryService storyService) {
        this.storyService = storyService;
    }

    @PostMapping("/stories")
    public ResponseEntity<StoryResponse> create(AuthenticatedUser user, @RequestBody CreateStoryRequest request) {
        StoryResponse response = storyService.create(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/stories")
    public List<StoryResponse> feed(AuthenticatedUser user) {
        return storyService.feed(user.id());
    }

    @GetMapping("/profiles/{id}/stories")
    public List<StoryResponse> byUser(AuthenticatedUser user, @PathVariable UUID id) {
        return storyService.listByUser(user.id(), id);
    }

    @DeleteMapping("/stories/{id}")
    public ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID id) {
        storyService.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/stories/{id}/views")
    public ResponseEntity<Void> view(AuthenticatedUser user, @PathVariable UUID id) {
        storyService.markViewed(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/stories/{id}/views")
    public List<ProfileSummary> viewers(AuthenticatedUser user, @PathVariable UUID id,
                                        @RequestParam(required = false) Integer limit,
                                        @RequestParam(required = false) Integer offset) {
        return storyService.viewers(user.id(), id,
                Validation.clampLimit(limit, 50, 100), Validation.clampOffset(offset));
    }
}
