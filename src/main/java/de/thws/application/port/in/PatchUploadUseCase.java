package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.models.Upload;
import de.thws.application.domain.result.SingleResult;

public interface PatchUploadUseCase {
    SingleResult<Upload> patchFile(SessionToken sessionToken, UploadId uploadId, Long ttlSeconds, Integer viewLimit);
}
