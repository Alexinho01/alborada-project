package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;
import java.time.LocalDateTime;

@Entity
@Table(name = "enlaces_acceso")
@Data
public class EnlaceAcceso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    // SHA-256 del código enviado; el original no se guarda
    @Column(nullable = false, unique = true, columnDefinition = "text")
    private String codigo;

    @Column(nullable = false)
    private LocalDateTime vence;

    @Column(nullable = false)
    private boolean usado;
}
