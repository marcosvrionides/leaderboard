package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Shrinks photos stored before the size limit was lowered (1600px to
 * 1280px), to save database space. Runs on every startup but only touches
 * photos still over the limit, so after the first run it does nothing.
 * A photo that can't be processed is left as it is; startup never fails.
 */
@Component
public class PhotoResizeMigration implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(PhotoResizeMigration.class);

    private final PhotoRepository photos;
    private final TransactionTemplate transactions;

    public PhotoResizeMigration(PhotoRepository photos, TransactionTemplate transactions) {
        this.photos = photos;
        this.transactions = transactions;
    }

    @Override
    public void run(String... args) {
        List<String> ids = photos.findIdsLargerThan(PhotoProcessor.MAX_SIDE);
        if (ids.isEmpty()) {
            return;
        }
        long before = 0;
        long after = 0;
        int done = 0;
        for (String id : ids) {
            try {
                long[] sizes = transactions.execute(status -> shrink(id));
                if (sizes != null) {
                    before += sizes[0];
                    after += sizes[1];
                    done++;
                }
            } catch (RuntimeException e) {
                log.warn("Couldn't shrink photo {}: {}", id, e.getMessage());
            }
        }
        log.info("Shrank {} of {} photo(s) to at most {}px: {} KB -> {} KB.",
                done, ids.size(), PhotoProcessor.MAX_SIDE, before / 1024, after / 1024);
    }

    /** Re-processes one photo one at a time, so only one is in memory at once. */
    private long[] shrink(String id) {
        MatchPhoto photo = photos.findById(id).orElse(null);
        if (photo == null) {
            return null;
        }
        long before = photo.getData().length;
        PhotoProcessor.Processed out = PhotoProcessor.process(photo.getData());
        photo.setData(out.jpeg());
        photo.setWidth(out.width());
        photo.setHeight(out.height());
        photos.save(photo);
        return new long[]{before, out.jpeg().length};
    }
}
