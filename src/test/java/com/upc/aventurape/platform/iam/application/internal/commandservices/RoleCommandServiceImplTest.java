package com.upc.aventurape.platform.iam.application.internal.commandservices;

import com.upc.aventurape.platform.iam.domain.model.commands.SeedRolesCommand;
import com.upc.aventurape.platform.iam.domain.model.entities.Role;
import com.upc.aventurape.platform.iam.domain.model.valueobjects.Roles;
import com.upc.aventurape.platform.iam.infrastructure.persistence.jpa.repositories.RoleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RoleCommandServiceImpl - roles base (US07, US19, US27)")
class RoleCommandServiceImplTest {

    @Mock
    private RoleRepository roleRepository;

    @Test
    @DisplayName("Crea los tres roles (aventurero, emprendedor y administrador) cuando no existen")
    void seedCreatesAllRolesWhenMissing() {
        // Arrange
        when(roleRepository.existsByName(any())).thenReturn(false);
        var service = new RoleCommandServiceImpl(roleRepository);

        // Act
        service.handle(new SeedRolesCommand());

        // Assert
        var captor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository, times(3)).save(captor.capture());
        List<Roles> created = captor.getAllValues().stream().map(Role::getName).toList();
        assertEquals(List.of(Roles.ROLE_ADVENTUROUS, Roles.ROLE_ADMIN, Roles.ROLE_ENTREPRENEUR), created);
    }

    @Test
    @DisplayName("No duplica los roles que ya existen")
    void seedSkipsExistingRoles() {
        // Arrange
        when(roleRepository.existsByName(Roles.ROLE_ADVENTUROUS)).thenReturn(true);
        when(roleRepository.existsByName(Roles.ROLE_ADMIN)).thenReturn(true);
        when(roleRepository.existsByName(Roles.ROLE_ENTREPRENEUR)).thenReturn(false);
        var service = new RoleCommandServiceImpl(roleRepository);

        // Act
        service.handle(new SeedRolesCommand());

        // Assert
        var captor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository, times(1)).save(captor.capture());
        assertEquals(Roles.ROLE_ENTREPRENEUR, captor.getValue().getName());
    }
}
