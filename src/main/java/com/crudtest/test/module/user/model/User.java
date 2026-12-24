package com.crudtest.test.module.user.model;

import com.crudtest.test.module.plan.model.Plan;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "users")
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
@Builder
public class User implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "plan_id", nullable = false)
    private Plan planId;
    @ManyToOne
    @JoinColumn(name = "role_id", nullable = false)
    private Role roleId;
    private String firstName;
    private String lastName;
    private String username;
    @Column(name = "birth_date")
    private LocalDate birthDate;
    private String email;
    private String password;
    private String phoneNumber;
    private LocalDate createdAt;
    @Embedded
    private Address address;
    @Column(name = "active")
    private boolean active;
    @Enumerated(EnumType.STRING)
    private Status status;
    private String uuid;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(roleId.getName()));
    }

    // Para Spring Security el identificador es el correo. El nombre que ven los
    // demás es getProfileName(): confundirlos publicaba el correo de todos.
    @Override
    public String getUsername() {
        return email;
    }

    public String getProfileName() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        // Solo una cuenta activa puede iniciar sesión o usar su token: un
        // usuario PENDING tiene que completar el registro primero
        return active && status == Status.ACTIVE;
    }
}
