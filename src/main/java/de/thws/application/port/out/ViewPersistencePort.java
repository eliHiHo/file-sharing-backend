package de.thws.application.port.out;

import de.thws.application.domain.models.View;
import de.thws.application.domain.result.NoContentResult;

public interface ViewPersistencePort {

    NoContentResult save(View view);

}
