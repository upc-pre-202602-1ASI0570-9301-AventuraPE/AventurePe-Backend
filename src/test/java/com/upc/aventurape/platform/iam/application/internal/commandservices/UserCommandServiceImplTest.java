package com.upc.aventurape.platform.iam.application.internal.commandservices;

import com.upc.aventurape.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.upc.aventurape.platform.iam.application.internal.outboundservices.tokens.TokenService;
import com.upc.aventurape.platform.iam.domain.model.aggregates.User;
import com.upc.aventurape.platform.iam.domain.model.commands.SignInCommand;
import com.upc.aventurape.platform.iam.domain.model.commands.SignUpCommand;
import com.upc.aventurape.platform.iam.domain.model.commands.UpdateProofingEntrepreneureCommand;
import com.upc.aventurape.platform.iam.domain.model.entities.Role;
import com.upc.aventurape.platform.iam.domain.model.valueobjects.Roles;
import com.upc.aventurape.platform.iam.infrastructure.persistence.jpa.repositories.RoleRepository;
import com.upc.aventurape.platform.iam.infrastructure.persistence.jpa.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserCommandServiceImpl - US07, US08, US19, US20, US25")
class UserCommandServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private HashingService hashingService;
    @Mock
    private TokenService tokenService;
    @Mock
    private RoleRepository roleRepository;

    private UserCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserCommandServiceImpl(userRepository, hashingService, tokenService, roleRepository);
    }

    private SignUpCommand signUpCommand(Roles role) {
        return new SignUpCommand("lucia_vargas", "Aventura123!", "lucia@mail.com", List.of(new Role(role)));
    }

    // ---------------------------------------------------------------- US07 / US19: registro

    @Test
    @DisplayName("US07 E1: registra un aventurero con la contraseña cifrada y el rol de aventurero")
    void signUpAdventurerCreatesAccount() {
        // Arrange
        var persistedRole = new Role(Roles.ROLE_ADVENTUROUS);
        when(userRepository.existsByUsername("lucia_vargas")).thenReturn(false);
        when(userRepository.existsByEmail("lucia@mail.com")).thenReturn(false);
        when(roleRepository.findByName(Roles.ROLE_ADVENTUROUS)).thenReturn(Optional.of(persistedRole));
        when(hashingService.encode("Aventura123!")).thenReturn("hash-bcrypt");
        when(userRepository.findByUsername("lucia_vargas")).thenAnswer(inv -> {
            var saved = new User("lucia_vargas", "hash-bcrypt", "lucia@mail.com", List.of(persistedRole));
            return Optional.of(saved);
        });

        // Act
        var result = service.handle(signUpCommand(Roles.ROLE_ADVENTUROUS));

        // Assert
        var captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("lucia_vargas", saved.getUsername());
        assertEquals("lucia@mail.com", saved.getEmail());
        assertEquals("hash-bcrypt", saved.getPassword(), "la contraseña no debe guardarse en texto plano");
        assertTrue(saved.getRoles().contains(persistedRole));
        assertTrue(result.isPresent());
    }

    @Test
    @DisplayName("US19 E1: registra un emprendedor con el rol de emprendedor")
    void signUpEntrepreneurCreatesAccount() {
        // Arrange
        var persistedRole = new Role(Roles.ROLE_ENTREPRENEUR);
        when(roleRepository.findByName(Roles.ROLE_ENTREPRENEUR)).thenReturn(Optional.of(persistedRole));
        when(hashingService.encode(any())).thenReturn("hash");
        when(userRepository.findByUsername("lucia_vargas")).thenReturn(Optional.of(new User()));

        // Act
        service.handle(signUpCommand(Roles.ROLE_ENTREPRENEUR));

        // Assert
        var captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(1, captor.getValue().getRoles().size());
        assertTrue(captor.getValue().getRoles().contains(persistedRole));
    }

    @Test
    @DisplayName("US07 E2 / US19 E2: rechaza el registro si el nombre de usuario ya existe")
    void signUpFailsWhenUsernameAlreadyExists() {
        when(userRepository.existsByUsername("lucia_vargas")).thenReturn(true);

        var ex = assertThrows(RuntimeException.class, () -> service.handle(signUpCommand(Roles.ROLE_ADVENTUROUS)));

        assertEquals("Username already exists", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("US07 E2 / US19 E2: rechaza el registro si el correo ya está registrado")
    void signUpFailsWhenEmailAlreadyExists() {
        when(userRepository.existsByUsername("lucia_vargas")).thenReturn(false);
        when(userRepository.existsByEmail("lucia@mail.com")).thenReturn(true);

        var ex = assertThrows(RuntimeException.class, () -> service.handle(signUpCommand(Roles.ROLE_ADVENTUROUS)));

        assertEquals("Email already exists", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("US07 E2: rechaza el registro si el rol solicitado no existe")
    void signUpFailsWhenRoleDoesNotExist() {
        when(roleRepository.findByName(Roles.ROLE_ADVENTUROUS)).thenReturn(Optional.empty());

        var ex = assertThrows(RuntimeException.class, () -> service.handle(signUpCommand(Roles.ROLE_ADVENTUROUS)));

        assertEquals("Role name not found", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- US08 / US20: inicio de sesión

    @Test
    @DisplayName("US08 E1 / US20 E1: con credenciales correctas devuelve el usuario y un token")
    void signInWithValidCredentialsReturnsUserAndToken() {
        // Arrange
        var user = new User("lucia_vargas", "hash", "lucia@mail.com");
        when(userRepository.findByUsername("lucia_vargas")).thenReturn(Optional.of(user));
        when(hashingService.matches("Aventura123!", "hash")).thenReturn(true);
        when(tokenService.generateToken("lucia_vargas")).thenReturn("jwt-token");

        // Act
        var result = service.handle(new SignInCommand("lucia_vargas", "Aventura123!"));

        // Assert
        assertTrue(result.isPresent());
        assertSame(user, result.get().getLeft());
        assertEquals("jwt-token", result.get().getRight());
    }

    @Test
    @DisplayName("US08 E2 / US20 E2: con contraseña incorrecta lanza error y no genera token")
    void signInWithWrongPasswordFails() {
        var user = new User("lucia_vargas", "hash", "lucia@mail.com");
        when(userRepository.findByUsername("lucia_vargas")).thenReturn(Optional.of(user));
        when(hashingService.matches("mala", "hash")).thenReturn(false);

        var ex = assertThrows(RuntimeException.class, () -> service.handle(new SignInCommand("lucia_vargas", "mala")));

        assertEquals("Invalid password", ex.getMessage());
        verify(tokenService, never()).generateToken(any());
    }

    @Test
    @DisplayName("US08 E2 / US20 E2: con usuario inexistente lanza error y no genera token")
    void signInWithUnknownUserFails() {
        when(userRepository.findByUsername("fantasma")).thenReturn(Optional.empty());

        var ex = assertThrows(RuntimeException.class, () -> service.handle(new SignInCommand("fantasma", "x")));

        assertEquals("User not found", ex.getMessage());
        verify(hashingService, never()).matches(any(), any());
        verify(tokenService, never()).generateToken(any());
    }

    // ---------------------------------------------------------------- US25: comprobante de pago

    @Test
    @DisplayName("US25 E1: guarda el comprobante de pago del emprendedor")
    void updateProofingStoresReceipt() {
        // Arrange
        var user = new User("andes_trek", "hash", "contacto@andestrek.pe");
        when(userRepository.hasEntrepreneurRole(2L)).thenReturn(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        // Act
        service.updateProofingEntrepreneure(new UpdateProofingEntrepreneureCommand(2L, "data:image/png;base64,AAA"));

        // Assert
        assertEquals("data:image/png;base64,AAA", user.getProofingEntrepreneure());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("US25 E2: un nuevo comprobante reemplaza al anterior")
    void updateProofingReplacesPreviousReceipt() {
        var user = new User("andes_trek", "hash", "contacto@andestrek.pe");
        user.setProofingEntrepreneure("comprobante-viejo");
        when(userRepository.hasEntrepreneurRole(2L)).thenReturn(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        service.updateProofingEntrepreneure(new UpdateProofingEntrepreneureCommand(2L, "comprobante-nuevo"));

        assertEquals("comprobante-nuevo", user.getProofingEntrepreneure());
    }

    @Test
    @DisplayName("US25 E3: no se puede enviar un comprobante vacío")
    void proofingCommandRejectsBlankReceipt() {
        assertThrows(IllegalArgumentException.class, () -> new UpdateProofingEntrepreneureCommand(2L, ""));
        assertThrows(IllegalArgumentException.class, () -> new UpdateProofingEntrepreneureCommand(2L, "   "));
        assertThrows(IllegalArgumentException.class, () -> new UpdateProofingEntrepreneureCommand(2L, null));
    }

    @Test
    @DisplayName("US25: el comando exige un id de usuario")
    void proofingCommandRequiresUserId() {
        assertThrows(IllegalArgumentException.class, () -> new UpdateProofingEntrepreneureCommand(null, "img"));
    }

    @Test
    @DisplayName("US25: un usuario sin rol de emprendedor no puede subir comprobante")
    void updateProofingDeniedForNonEntrepreneur() {
        when(userRepository.hasEntrepreneurRole(7L)).thenReturn(false);

        var ex = assertThrows(IllegalArgumentException.class,
                () -> service.updateProofingEntrepreneure(new UpdateProofingEntrepreneureCommand(7L, "img")));

        assertTrue(ex.getMessage().contains("entrepreneur role"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("US25: falla si el usuario emprendedor no existe")
    void updateProofingFailsWhenUserNotFound() {
        when(userRepository.hasEntrepreneurRole(99L)).thenReturn(true);
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        var ex = assertThrows(IllegalArgumentException.class,
                () -> service.updateProofingEntrepreneure(new UpdateProofingEntrepreneureCommand(99L, "img")));

        assertTrue(ex.getMessage().contains("99"));
        verify(userRepository, never()).save(any());
    }
}
