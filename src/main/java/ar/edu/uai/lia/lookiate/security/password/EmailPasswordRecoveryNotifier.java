package ar.edu.uai.lia.lookiate.security.password;

import ar.edu.uai.lia.lookiate.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Manda el código por email. Spring Boot crea el JavaMailSender solo si está configurado
 * el servidor SMTP (variable SPRING_MAIL_HOST y compañía). Sin SMTP:
 * <ul>
 *   <li>en la demo local (app.security.recovery.log-codes=true) el código se escribe en el log;</li>
 *   <li>en producción no se envía nada y queda un aviso en el log: un administrador
 *       puede blanquear la contraseña desde Administración.</li>
 * </ul>
 */
@Component
public class EmailPasswordRecoveryNotifier implements PasswordRecoveryNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailPasswordRecoveryNotifier.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final boolean logCodes;

    public EmailPasswordRecoveryNotifier(ObjectProvider<JavaMailSender> mailSender,
                                         @Value("${app.security.recovery.mail-from:}") String from,
                                         @Value("${app.security.recovery.log-codes:false}") boolean logCodes) {
        this.mailSender = mailSender;
        this.from = from;
        this.logCodes = logCodes;
    }

    @Override
    public void sendRecoveryCode(User user, String code, Duration validity) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            if (logCodes) {
                log.info("[demo local] Código de recuperación para {}: {} (vence en {} minutos)",
                        user.getEmail(), code, validity.toMinutes());
            } else {
                log.warn("No hay servidor de correo configurado: no se pudo enviar el código de recuperación");
            }
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (!from.isBlank()) {
            message.setFrom(from);
        }
        message.setTo(user.getEmail());
        message.setSubject("LookIAte - Código para recuperar tu contraseña");
        message.setText("""
                Hola %s:

                Tu código para crear una nueva contraseña en LookIAte es: %s

                Vence en %d minutos y se puede usar una sola vez.
                Si no lo pediste, ignorá este mensaje: tu contraseña no cambia.
                """.formatted(user.getUserName(), code, validity.toMinutes()));
        try {
            sender.send(message);
        } catch (MailException e) {
            // No se informa a quien lo pidió (no revela si la cuenta existe).
            log.warn("No se pudo enviar el email de recuperación: {}", e.getMessage());
        }
    }
}
