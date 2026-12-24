package com.crudtest.test.module.plan.model;

import java.math.BigDecimal;
import jakarta.validation.constraints.PositiveOrZero;
import com.crudtest.test.module.user.model.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;
    private String description;
    @PositiveOrZero // el plan por defecto es gratis
    private BigDecimal price;
    private String benefits;
    @Column (name = "screen_limit")
    @Positive
    private int screenLimit;

    @OneToMany(mappedBy = "planId", cascade = CascadeType.PERSIST)
    @JsonIgnore
    private List<User> users;

}
