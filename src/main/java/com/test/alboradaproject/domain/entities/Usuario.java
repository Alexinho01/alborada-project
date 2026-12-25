package com.test.alboradaproject.domain.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "usuarios")
@Data
// Cada operación escribe solo lo que cambió: un cambio de rol no repone la contraseña anterior
@DynamicUpdate
// Solo por id: si el hash cambiara con los datos, Hibernate borraría los vínculos de un apoderado editado
@EqualsAndHashCode(of = "id")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    // Solo para los papeles. No es único, así no se sabe si un RUT ajeno tiene cuenta
    private String rut;

    @Column(unique = true)
    private String email;

    @Column(length = 20, unique = true)
    private String telefono;

    // Hash, nunca la contraseña en claro
    @JsonIgnore
    @ToString.Exclude
    @Column(columnDefinition = "text")
    private String contrasena;

    // @ColumnDefault permite a ddl-auto agregar la columna si ya hay usuarios
    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean activo = true;

    @Column(name = "ultimo_rol", columnDefinition = "text")
    private String ultimoRol;

    @Column(name = "intentos_fallidos", nullable = false)
    @ColumnDefault("0")
    private int intentosFallidos = 0;

    @Column(name = "bloqueado_hasta")
    private LocalDateTime bloqueadoHasta;

    @ManyToOne
    @JoinColumn(name = "unidad_id")
    private Unidad unidad;

    @ManyToMany(fetch = FetchType.EAGER)

    @JoinTable(
            name = "usuarios_roles",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();
}