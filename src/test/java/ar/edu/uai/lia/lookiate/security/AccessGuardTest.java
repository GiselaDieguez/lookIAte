package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Outfit;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.model.Wardrobe;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessGuardTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private GarmentRepository garmentRepository;
    @Mock
    private OutfitRepository outfitRepository;
    @Mock
    private WardrobeRepository wardrobeRepository;

    @InjectMocks
    private AccessGuard guard;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void loginAs(String userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new AuthenticatedUser(userId), null, List.of()));
    }

    private static HttpStatus statusOf(Throwable e) {
        return HttpStatus.valueOf(((ResponseStatusException) e).getStatusCode().value());
    }

    private static Wardrobe wardrobeOf(String userId) {
        User owner = new User();
        owner.setUserId(userId);
        Wardrobe w = new Wardrobe();
        w.setWardrobeId("w-" + userId);
        w.setUser(owner);
        return w;
    }

    @Test
    void withoutLoginIsUnauthorized() {
        assertThatThrownBy(guard::currentUserId)
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void requireSelfAllowsOnlyTheSameUser() {
        loginAs("u1");

        assertThatCode(() -> guard.requireSelf("u1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.requireSelf("u2"))
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void garmentOfAnotherUserIsForbidden() {
        loginAs("u1");
        Garment garment = new Garment();
        garment.setWardrobe(wardrobeOf("u2"));
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));

        assertThatThrownBy(() -> guard.requireGarmentOwner("g1"))
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void ownGarmentIsAllowed() {
        loginAs("u1");
        Garment garment = new Garment();
        garment.setWardrobe(wardrobeOf("u1"));
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));

        assertThatCode(() -> guard.requireGarmentOwner("g1")).doesNotThrowAnyException();
    }

    @Test
    void missingOutfitIsNotFound() {
        loginAs("u1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guard.requireOutfitOwner("o1"))
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void outfitOfAnotherUserIsForbidden() {
        loginAs("u1");
        Outfit outfit = new Outfit();
        outfit.setUserId("u2");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));

        assertThatThrownBy(() -> guard.requireOutfitOwner("o1"))
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void defaultWardrobeIsCreatedWhenTheUserHasNone() {
        loginAs("u1");
        User me = new User();
        me.setUserId("u1");
        when(userRepository.findById("u1")).thenReturn(Optional.of(me));
        when(wardrobeRepository.findByUser("u1")).thenReturn(List.of());
        when(wardrobeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Wardrobe wardrobe = guard.defaultWardrobe();

        assertThat(wardrobe.getName()).isEqualTo("Mi armario");
        assertThat(wardrobe.getUser()).isSameAs(me);
    }
}
