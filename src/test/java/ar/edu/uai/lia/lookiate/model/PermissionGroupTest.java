package ar.edu.uai.lia.lookiate.model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Patrón Composite: los grupos suman los permisos de sus miembros, en cualquier nivel. */
class PermissionGroupTest {

    private final Permission read = new Permission("LEER", "Leer", null);
    private final Permission write = new Permission("ESCRIBIR", "Escribir", null);
    private final Permission backup = new Permission("BACKUP", "Backup", null);

    @Test
    void aPermissionIsALeafWithItsOwnCode() {
        assertThat(read.permissionCodes()).containsExactly("LEER");
        assertThat(read.isComposite()).isFalse();
    }

    @Test
    void aGroupCollectsThePermissionsOfNestedGroups() {
        PermissionGroup editors = new PermissionGroup("g1", "Editores", null, false);
        editors.add(read);
        editors.add(write);
        PermissionGroup admins = new PermissionGroup("g2", "Admins", null, false);
        admins.add(editors);
        admins.add(backup);

        assertThat(admins.permissionCodes()).containsExactlyInAnyOrder("LEER", "ESCRIBIR", "BACKUP");
        assertThat(admins.includes(write)).isTrue();
        assertThat(editors.includes(backup)).isFalse();
    }

    @Test
    void aGroupCannotContainItselfEvenIndirectly() {
        PermissionGroup a = new PermissionGroup("a", "A", null, false);
        PermissionGroup b = new PermissionGroup("b", "B", null, false);
        a.add(b);

        assertThatThrownBy(() -> b.add(a)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ciclo");
        assertThatThrownBy(() -> a.add(a)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replacingMembersWithACycleKeepsThePreviousMembers() {
        PermissionGroup a = new PermissionGroup("a", "A", null, false);
        PermissionGroup b = new PermissionGroup("b", "B", null, false);
        a.add(b);
        b.add(read);

        assertThatThrownBy(() -> b.replaceMembers(Set.of(write, a))).isInstanceOf(IllegalArgumentException.class);
        assertThat(b.permissionCodes()).containsExactly("LEER");
    }

    @Test
    void aUserGetsThePermissionsOfAllItsProfiles() {
        PermissionGroup editors = new PermissionGroup("g1", "Editores", null, false);
        editors.add(read);
        User user = new User();
        user.getProfiles().add(editors);
        user.getProfiles().add(backup);

        assertThat(user.getPermissions()).containsExactly("BACKUP", "LEER");
        assertThat(user.hasPermission("ESCRIBIR")).isFalse();
        assertThat(user.getProfileNames()).containsExactly("Backup", "Editores");
    }
}
