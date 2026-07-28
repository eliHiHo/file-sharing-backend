package de.thws.application.port.out;

import de.thws.application.domain.models.Upload;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.CollectionResult;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import java.io.InputStream;
import java.time.Instant;


public interface UploadPersistencePort {

    // changed: return persistence outcome including saved Upload (id, timestamps, ...)
    SingleResult<Upload> save(Upload upload);

    SingleResult<Upload> findById(UploadId id);

    NoContentResult delete(UploadId id);

    NoContentResult updateViewCount(UploadId uploadId, int newViewCount);

    SingleResult<InputStream> openContent(UploadId uploadId);

    CollectionResult<Upload> findInboxByOwner(UserId userId, int offset, int size, String search);

    NoContentResult deleteExpiredUploads(Instant now);

    // added: persist actual content (stream) and return NoContentResult for status/errors
    NoContentResult saveContent(UploadId uploadId, InputStream content, long sizeBytes);
}
