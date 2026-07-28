package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.Upload;
import de.thws.application.domain.result.SingleResult;

import java.io.InputStream;
import java.time.Instant;

public interface UploadFileUseCase {

    SingleResult<Upload> uploadFile(
            SessionToken token,
            String filename,
            InputStream content,
            long sizeBytes,
            String purpose,
            Instant expiresAt,
            int viewLimit
    );
}
