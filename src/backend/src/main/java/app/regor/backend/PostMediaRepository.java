package app.regor.backend;

import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;





@Repository
class PostMediaRepository {
    private static final RowMapper<PostMedia> POST_MEDIA_MAPPER = (ResultSet rs, int rowNum) -> new PostMedia(
            rs.getObject("id", UUID.class),
            rs.getObject("post_id", UUID.class),
            MediaKind.fromValue(rs.getString("media_type")),
            rs.getString("media_path"),
            null,
            rs.getObject("created_at", OffsetDateTime.class)
    );

    private final JdbcTemplate jdbc;

    PostMediaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void insertAll(UUID postId, List<MediaInput> media) {
        if (media.isEmpty()) {
            return;
        }
        List<Object[]> batch = new ArrayList<>();
        int position = 0;
        for (MediaInput input : media) {
            batch.add(new Object[] {postId, input.mediaType().getValue(), input.mediaPath(), position});
            position++;
        }
        jdbc.batchUpdate("INSERT INTO post_media (post_id, media_type, media_path, position) VALUES (?, ?, ?, ?)", batch);
    }

    Map<UUID, List<PostMedia>> findByPostIds(Collection<UUID> postIds) {
        Map<UUID, List<PostMedia>> grouped = new LinkedHashMap<>();
        if (postIds.isEmpty()) {
            return grouped;
        }
        String sql = "SELECT * FROM post_media WHERE post_id IN (" + SqlSupport.placeholders(postIds.size())
                + ") ORDER BY post_id, position";
        List<PostMedia> rows = jdbc.query(sql, POST_MEDIA_MAPPER, postIds.toArray());
        for (PostMedia media : rows) {
            List<PostMedia> list = grouped.get(media.postId());
            if (list == null) {
                list = new ArrayList<>();
                grouped.put(media.postId(), list);
            }
            list.add(media);
        }
        return grouped;
    }
}
