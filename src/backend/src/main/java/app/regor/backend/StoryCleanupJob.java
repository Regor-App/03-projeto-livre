package app.regor.backend;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;



@Component
public class StoryCleanupJob {
    private static final Logger LOG = LoggerFactory.getLogger(StoryCleanupJob.class);

    private final JdbcTemplate jdbc;
    private final MediaService mediaService;

    public StoryCleanupJob(JdbcTemplate jdbc, MediaService mediaService) {
        this.jdbc = jdbc;
        this.mediaService = mediaService;
    }

    @Scheduled(fixedDelay = 600000, initialDelay = 60000)
    public void removeExpiredStories() {
        List<String> paths = jdbc.queryForList(
                "DELETE FROM stories WHERE expires_at < CURRENT_TIMESTAMP RETURNING media_path", String.class);
        if (paths.isEmpty()) {
            return;
        }
        mediaService.removeAll(paths);
        LOG.info("Removed {} expired stories", paths.size());
    }
}
