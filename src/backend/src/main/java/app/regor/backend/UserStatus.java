package app.regor.backend;

import java.time.OffsetDateTime;

public record UserStatus(
        boolean suspended,
        boolean banned,
        OffsetDateTime timeoutEnd,
        String timeoutMessage
) {}
