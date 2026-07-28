package de.thws.application.port.in;

import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.Upload;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.result.SingleResult;

public interface GetFileMetadataUseCase {
     SingleResult<Upload> getFileMetadata(SessionToken sessionToken, UploadId uploadId);
}
