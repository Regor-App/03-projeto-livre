package app.regor.backend;

import java.util.UUID;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;



@RestController
@RequestMapping("/api/likes")
public class LikeController {
    private final LikeService likeService;

    public LikeController(LikeService likeService) {
        this.likeService = likeService;
    }

    @PutMapping("/{type}/{targetId}")
    public LikeResponse like(AuthenticatedUser user, @PathVariable String type, @PathVariable UUID targetId) {
        return likeService.like(user.id(), type, targetId);
    }

    @DeleteMapping("/{type}/{targetId}")
    public LikeResponse unlike(AuthenticatedUser user, @PathVariable String type, @PathVariable UUID targetId) {
        return likeService.unlike(user.id(), type, targetId);
    }
}
