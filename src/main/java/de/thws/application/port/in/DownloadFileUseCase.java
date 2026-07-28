package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.result.SingleResult;

import java.io.InputStream;

public interface DownloadFileUseCase {

    SingleResult<InputStream> downloadFile(
            SessionToken sessionToken,
            UploadId uploadId
    );
}
