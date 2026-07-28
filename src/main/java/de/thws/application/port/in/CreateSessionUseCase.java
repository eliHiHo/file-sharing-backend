package de.thws.application.port.in;

import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.SingleResult;

public interface CreateSessionUseCase {

    SingleResult<Session> createSession(
            String username,
            String passwordSecret
    );
}
