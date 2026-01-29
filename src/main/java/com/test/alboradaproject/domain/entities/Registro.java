package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "registro_anual")
@Data
public class Registro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer anio;

    @ManyToOne
    @JoinColumn(name = "beneficiario_id", nullable = false)
    private Beneficiario beneficiario;


    @ManyToOne
    @JoinColumn(name = "unidad_actual_id", nullable = false)
    private Unidad unidadActual;

    //Si el registro fue creado desde otra unidad, se guarda el nombre de esa unidad
    @Column(name = "unidad_origen")
    private String unidadOrigen;

    private boolean esPrimerRegistro;


    //Cobro asociado al registro
    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "deuda_id")
    private Deuda deudaRegistro;
}