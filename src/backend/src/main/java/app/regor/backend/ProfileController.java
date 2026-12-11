package app.regor.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;




@RestController
@RequestMapping("/api")
public class ProfileController {
    private final ProfileService profileService;
    private final UserStatusService userStatusService;
    private final AccountService accountService;

    public ProfileController(ProfileService profileService, UserStatusService userStatusService,
                             AccountService accountService) {
        this.profileService = profileService;
        this.userStatusService = userStatusService;
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public ProfileResponse me(AuthenticatedUser user) {
        return profileService.getProfile(user.id(), user.id());
    }

    @PatchMapping("/me")
    public ProfileResponse updateMe(AuthenticatedUser user, @RequestBody UpdateProfileRequest request) {
        return profileService.updateOwn(user.id(), request);
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(AuthenticatedUser user) {
        accountService.delete(user.id());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/me/presence")
    public ResponseEntity<Void> presence(AuthenticatedUser user, @RequestBody PresenceRequest request) {
        userStatusService.setOnline(user.id(), request.online());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/profiles")
    public List<ProfileSummary> search(AuthenticatedUser user,
                                       @RequestParam(required = false) String search,
                                       @RequestParam(required = false) Integer limit) {
        int safeLimit = Validation.clampLimit(limit, 30, 50);
        return profileService.search(user.id(), search, safeLimit);
    }

    @GetMapping("/profiles/{id}")
    public ProfileResponse profile(AuthenticatedUser user, @PathVariable UUID id) {
        return profileService.getProfile(user.id(), id);
    }

    @GetMapping("/profiles/by-username/{username}")
    public ProfileResponse profileByUsername(AuthenticatedUser user, @PathVariable String username) {
        return profileService.getProfileByUsername(user.id(), username);
    }
}
