package de.thws.application.port.in;

import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.result.SingleResult;

public interface GetSessionUseCase {

    SingleResult<Session> getSession(
            SessionToken sessionToken
    );
}
