package de.thws.application.port.out;

import de.thws.application.domain.models.User;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;

public interface UserPersistencePort {

    SingleResult<User> save(User user);

    SingleResult<User> findById(UserId id);

    SingleResult<User> findByUsername(String username);

    SingleResult<Boolean> existsByUsername(String username);


}
