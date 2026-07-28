package de.thws.application.port.in;


import de.thws.application.domain.models.User;
import de.thws.application.domain.result.SingleResult;

public interface RegisterUserUseCase {

    SingleResult<User> registerUser(
            String username,
            String passwordSecret
    );
}
