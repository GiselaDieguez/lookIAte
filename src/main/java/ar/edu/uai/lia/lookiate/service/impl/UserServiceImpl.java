package ar.edu.uai.lia.lookiate.service.impl;

import ar.edu.uai.lia.lookiate.model.SubscriptionType;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.UUID;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    public UserServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public User registerUser(User user) {
        if (user.getUserId() == null) {
            user.setUserId(UUID.randomUUID().toString());
        }
        user.setCreatedAt(new Date());
        user.setIsActive(true);
        user.setSubscriptionType(validSubscription(user.getSubscriptionType()).name());
        return userRepository.save(user);
    }

    @Override
    public void updateProfile(String userId, String userName, String userLocation) {
        User user = getUserOrThrow(userId);
        user.updateProfile(userName, userLocation);
        userRepository.save(user);
    }

    @Override
    public void deactivateUser(String userId) {
        User user = getUserOrThrow(userId);
        user.deactivate();
        userRepository.save(user);
    }

    @Override
    public User getUserDetails(String userId) {
        return getUserOrThrow(userId);
    }

    @Override
    public void updateSubscription(String userId, String newType) {
        SubscriptionType type = validSubscription(newType);
        User user = getUserOrThrow(userId);
        user.changeSubscription(type.name());
        userRepository.save(user);
    }

    private SubscriptionType validSubscription(String value) {
        try {
            return SubscriptionType.from(value);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Tipo de suscripción inválido: " + value + ". Valores posibles: FREE, PREMIUM");
        }
    }

    private User getUserOrThrow(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
    }
}
