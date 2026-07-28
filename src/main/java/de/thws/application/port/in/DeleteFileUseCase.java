package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.result.NoContentResult;

public interface DeleteFileUseCase {

    NoContentResult deleteFile(
            SessionToken sessionToken,
            UploadId uploadId
    );
}
