package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.Upload;
import de.thws.application.domain.result.CollectionResult;

public interface ListInboxUseCase {

    CollectionResult<Upload> listInbox(
           SessionToken sessionToken,
           int offset,
           int size,
           String search
    );
}
