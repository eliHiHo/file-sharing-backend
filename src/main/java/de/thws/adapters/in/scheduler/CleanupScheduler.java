package de.thws.adapters.in.scheduler;

import de.thws.application.port.in.CleanupExpiredLogsUseCase;
import de.thws.application.port.in.CleanupExpiredSessionsUseCase;
import de.thws.application.port.in.CleanupExpiredUploadsUseCase;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class CleanupScheduler {

    @Inject
    CleanupExpiredSessionsUseCase sessionsCleanup;

    @Inject
    CleanupExpiredUploadsUseCase uploadsCleanup;

    @Inject
    CleanupExpiredLogsUseCase logsCleanup;

    @Scheduled(every = "{app.cleanup.sessions.every}")
    void cleanupSessions() {
        sessionsCleanup.cleanupExpiredSessions();
    }

    @Scheduled(every = "{app.cleanup.uploads.every}")
    void cleanupUploads() {
        uploadsCleanup.cleanupExpiredUploads();
    }

    @Scheduled(every = "{app.cleanup.logs.every}")
    void cleanupLogs() {
        logsCleanup.cleanupExpiredLogs();
    }
}
