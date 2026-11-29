package com.upc.aventurape.platform.iam.application.internal.queryservices;

import com.upc.aventurape.platform.iam.domain.model.aggregates.User;
import com.upc.aventurape.platform.iam.domain.model.entities.Role;
import com.upc.aventurape.platform.iam.domain.model.queries.GetAllRolesQuery;
import com.upc.aventurape.platform.iam.domain.model.queries.GetAllUsersQuery;
import com.upc.aventurape.platform.iam.domain.model.queries.GetRoleByNameQuery;
import com.upc.aventurape.platform.iam.domain.model.queries.GetUserByIdQuery;
import com.upc.aventurape.platform.iam.domain.model.queries.GetUserByUsernameQuery;
import com.upc.aventurape.platform.iam.domain.model.valueobjects.Roles;
import com.upc.aventurape.platform.iam.infrastructure.persistence.jpa.repositories.RoleRepository;
import com.upc.aventurape.platform.iam.infrastructure.persistence.jpa.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("User/Role query services - US08, US20, US29")
class UserAndRoleQueryServicesTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;

    @Test
    @DisplayName("Lista todos los usuarios registrados")
    void getAllUsers() {
        var users = List.of(new User("a", "p", "a@mail.com"), new User("b", "p", "b@mail.com"));
        when(userRepository.findAll()).thenReturn(users);

        var result = new UserQueryServiceImpl(userRepository).handle(new GetAllUsersQuery());

        assertEquals(2, result.size());
        assertEquals("a", result.get(0).getUsername());
    }

    @Test
    @DisplayName("Busca un usuario por id")
    void getUserById() {
        var user = new User("a", "p", "a@mail.com");
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        var result = new UserQueryServiceImpl(userRepository).handle(new GetUserByIdQuery(5L));

        assertSame(user, result.orElseThrow());
    }

    @Test
    @DisplayName("Devuelve vacío cuando el usuario no existe")
    void getUserByIdNotFound() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertTrue(new UserQueryServiceImpl(userRepository).handle(new GetUserByIdQuery(404L)).isEmpty());
    }

    @Test
    @DisplayName("Busca un usuario por nombre de usuario")
    void getUserByUsername() {
        var user = new User("lucia_vargas", "p", "l@mail.com");
        when(userRepository.findByUsername("lucia_vargas")).thenReturn(Optional.of(user));

        var result = new UserQueryServiceImpl(userRepository).handle(new GetUserByUsernameQuery("lucia_vargas"));

        assertEquals("l@mail.com", result.orElseThrow().getEmail());
    }

    @Test
    @DisplayName("Lista todos los roles")
    void getAllRoles() {
        when(roleRepository.findAll()).thenReturn(List.of(new Role(Roles.ROLE_ADMIN), new Role(Roles.ROLE_ADVENTUROUS)));

        var result = new RoleQueryServiceImpl(roleRepository).handle(new GetAllRolesQuery());

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Busca un rol por nombre")
    void getRoleByName() {
        when(roleRepository.findByName(Roles.ROLE_ENTREPRENEUR)).thenReturn(Optional.of(new Role(Roles.ROLE_ENTREPRENEUR)));

        var result = new RoleQueryServiceImpl(roleRepository).handle(new GetRoleByNameQuery(Roles.ROLE_ENTREPRENEUR));

        assertEquals(Roles.ROLE_ENTREPRENEUR, result.orElseThrow().getName());
    }
}
