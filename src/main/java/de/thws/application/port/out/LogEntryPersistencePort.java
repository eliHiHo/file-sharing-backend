package de.thws.application.port.out;

import de.thws.application.domain.models.LogEntry;
import de.thws.application.domain.result.NoContentResult;

import java.time.Instant;

public interface LogEntryPersistencePort {

    NoContentResult append(LogEntry entry);

    NoContentResult deleteExpiredLogs(Instant now);
}
