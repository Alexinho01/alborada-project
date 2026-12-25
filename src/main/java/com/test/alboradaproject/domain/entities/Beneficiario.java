package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "beneficiarios")
@Data
public class Beneficiario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    // Vacío hasta que la familia lo complete
    @Column(unique = true)
    private String rut;

    private LocalDate fechaNacimiento;

    @Column(columnDefinition = "text")
    private String nacionalidad;

    @Column(columnDefinition = "text")
    private String genero;

    @Column(columnDefinition = "text")
    private String nombreSocial;
    private String direccion;

    @ManyToOne
    @JoinColumn(name = "unidad_id", nullable = false)
    private Unidad unidad;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToMany
    @JoinTable(
            name = "beneficiarios_apoderados",
            joinColumns = @JoinColumn(name = "beneficiario_id"),
            inverseJoinColumns = @JoinColumn(name = "apoderado_id")
    )
    private Set<Usuario> apoderados = new HashSet<>();

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean activo = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patrulla_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Patrulla patrulla;

    // La etapa que le entregó el dirigente
    @Column(columnDefinition = "text")
    private String etapa;

    // Contacto de emergencia
    @Column(columnDefinition = "text")
    private String contactoNombre;

    @Column(length = 20)
    private String contactoTelefono;

    // Solo si se entregó el papel: no se guarda ningún dato de salud
    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean fichaMedica;

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean autorizaImagen;
}
