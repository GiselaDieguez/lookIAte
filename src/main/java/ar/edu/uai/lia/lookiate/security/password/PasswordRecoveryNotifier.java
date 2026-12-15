package ar.edu.uai.lia.lookiate.security.password;

import ar.edu.uai.lia.lookiate.model.User;

import java.time.Duration;

/** Entrega al usuario el código para recuperar la contraseña. */
public interface PasswordRecoveryNotifier {

    void sendRecoveryCode(User user, String code, Duration validity);
}
