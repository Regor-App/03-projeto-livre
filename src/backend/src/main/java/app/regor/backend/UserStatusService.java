package app.regor.backend;

import app.regor.backend.ApiExceptions.ForbiddenException;

import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;



@Service
public class UserStatusService {
    private static final RowMapper<UserStatus> STATUS_MAPPER = (ResultSet rs, int rowNum) -> new UserStatus(
            rs.getBoolean("is_suspended"),
            rs.getBoolean("is_banned"),
            rs.getObject("timeout_end", OffsetDateTime.class),
            rs.getString("timeout_message")
    );

    private final JdbcTemplate jdbc;

    public UserStatusService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void assertActive(UUID userId) {
        String sql = "SELECT is_suspended, is_banned, timeout_end, timeout_message FROM users_status WHERE user_id = ?";
        List<UserStatus> rows = jdbc.query(sql, STATUS_MAPPER, userId);
        if (rows.isEmpty()) {
            return;
        }
        UserStatus status = rows.get(0);
        if (status.banned()) {
            throw new ForbiddenException("This account has been banned");
        }
        if (status.suspended()) {
            throw new ForbiddenException("This account has been suspended");
        }
        OffsetDateTime end = status.timeoutEnd();
        if (end != null && end.isAfter(OffsetDateTime.now())) {
            String message = status.timeoutMessage();
            if (message == null || message.isBlank()) {
                message = "This account is in timeout";
            }
            throw new ForbiddenException(message);
        }
    }

    public void setOnline(UUID userId, boolean online) {
        String sql = "INSERT INTO users_status (user_id, is_online) VALUES (?, ?) "
                + "ON CONFLICT (user_id) DO UPDATE SET is_online = EXCLUDED.is_online, updated_at = CURRENT_TIMESTAMP";
        jdbc.update(sql, userId, online);
    }
}
