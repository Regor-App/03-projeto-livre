package app.regor.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;




@Service
public class AccountService {
    private static final String COLLECT_MEDIA_SQL =
            "SELECT pm.media_path FROM post_media pm JOIN posts p ON p.id = pm.post_id WHERE p.user_id = ? "
            + "UNION ALL SELECT media_path FROM stories WHERE user_id = ? "
            + "UNION ALL SELECT avatar_path FROM profiles WHERE id = ? AND avatar_path IS NOT NULL";

    private final JdbcTemplate jdbc;
    private final AuthService authService;
    private final MediaService mediaService;

    public AccountService(JdbcTemplate jdbc, AuthService authService, MediaService mediaService) {
        this.jdbc = jdbc;
        this.authService = authService;
        this.mediaService = mediaService;
    }

    public void delete(UUID userId) {
        List<String> paths = jdbc.queryForList(COLLECT_MEDIA_SQL, String.class, userId, userId, userId);
        authService.deleteUser(userId);
        mediaService.removeAll(paths);
    }
}
