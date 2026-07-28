package de.thws.application.port.out;

import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.SessionId;
import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;

import java.time.Instant;
import java.util.List;

public interface SessionPersistencePort {

    SingleResult<Session> save(Session session);

    SingleResult<Session> findByToken(SessionToken token);

    void deleteById(SessionId id);

    NoContentResult deleteExpiredSessions(Instant now);

}
