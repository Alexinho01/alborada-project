package com.test.alboradaproject.services;

import com.test.alboradaproject.domain.entities.Usuario;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.text.Collator;
import com.test.alboradaproject.domain.entities.Beneficiario;
import com.test.alboradaproject.domain.entities.Patrulla;
import com.test.alboradaproject.dto.*;
import com.test.alboradaproject.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// La lista de la unidad, con datos de menores: solo dirigentes y administrador
@Service
public class ListaService {

    @Autowired
    private Clock reloj;

    @Autowired
    private AlcanceUnidad alcance;

    @Autowired
    private BeneficiarioRepository beneficiarioRepo;

    @Autowired
    private CobroRepository cobroRepo;

    @Autowired
    private DeudaRepository deudaRepo;

    @Autowired
    private PatrullaRepository patrullaRepo;

    private static final Set<String> ROLES_DE_UNIDAD = Set.of("ROLE_RESPONSABLE_UNIDAD", "ROLE_ASISTENTE_UNIDAD");

    @Autowired
    private UnidadRepository unidadRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    @Autowired
    private RegistroService registroService;

    @Autowired
    private CambioService cambioService;

    @Transactional(readOnly = true)
    public ListaResponse lista(Long pedida, Long operadorId, String rol) {
        Long unidadId = alcance.consultar(pedida, operadorId, rol);
        boolean todo = unidadId == null;
        boolean sinMontos = rol.equals("ROLE_ASISTENTE_UNIDAD");
        LocalDate hoy = LocalDate.now(reloj);
        // La temporada va de abril a marzo
        int anio = hoy.getMonthValue() <= 3 ? hoy.getYear() - 1 : hoy.getYear();

        List<CobroColumnaFila> cobros = cobroRepo.deLaLista(todo, unidadId,
                LocalDate.of(anio, 4, 1), LocalDate.of(anio + 1, 3, 31));
        // Por beneficiario y cobro: si lo pagó
        Map<Long, Map<Long, Boolean>> pagados = deudaRepo
                .deBeneficios(cobros.stream().map(CobroColumnaFila::id).toList()).stream()
                .filter(d -> !d.estado().equals("ANULADA"))
                .collect(Collectors.groupingBy(DeudaBeneficioFila::beneficiarioId,
                        Collectors.toMap(DeudaBeneficioFila::cobroId, d -> d.estado().equals("PAGADO"))));
        Map<Long, BigDecimal> atrasados = sinMontos ? Map.of() : deudaRepo.atrasadas(hoy, todo, unidadId).stream()
                .collect(Collectors.toMap(DeudaFila::beneficiarioId, DeudaFila::falta, BigDecimal::add));

        List<ListaResponse.Persona> personas = beneficiarioRepo
                .lista(todo, unidadId, YearMonth.of(anio, Month.APRIL).toString()).stream()
                .map(b -> persona(b, cobros, pagados.getOrDefault(b.id(), Map.of()),
                        sinMontos ? null : atrasados.getOrDefault(b.id(), BigDecimal.ZERO), hoy))
                .toList();
        return new ListaResponse(cobros.stream()
                .map(c -> new ListaResponse.Cobro(c.id(), c.motivo(), sinMontos ? null : c.monto()))
                .toList(), personas, inactivos(todo, unidadId));
    }

    private List<ListaResponse.Inactivo> inactivos(boolean todo, Long unidadId) {
        List<InactivoFila> filas = beneficiarioRepo.inactivos(todo, unidadId);
        Map<Long, CambiosResponse.Estancia> estancias = cambioService
                .estancias(filas.stream().map(InactivoFila::id).toList());
        return filas.stream()
                .map(f -> new ListaResponse.Inactivo(f.id(), f.nombre(), f.unidad(),
                        estancias.get(f.id()).situacion(), estancias.get(f.id()).desde()))
                .toList();
    }

    // Quiénes llevan la unidad de quien pregunta, con el Responsable primero
    @Transactional(readOnly = true)
    public List<DirigenteUnidadResponse> dirigentes(Long operadorId) {
        Long unidadId = alcance.de(operadorId);
        if (unidadId == null) {
            return List.of();
        }
        Usuario tesorero = unidadRepo.findById(unidadId).orElseThrow().getTesorero();
        List<Long> ids = usuarioRepo.dirigentesDe(unidadId).stream().map(OpcionResponse::id).toList();
        Collator porNombre = Collator.getInstance(Locale.forLanguageTag("es"));
        return usuarioRepo.cuentas(ids).stream()
                .collect(Collectors.groupingBy(CuentaFila::id))
                .values().stream()
                .map(filas -> new DirigenteUnidadResponse(filas.getFirst().nombre(),
                        filas.stream().map(CuentaFila::rol).filter(ROLES_DE_UNIDAD::contains)
                                .sorted(Comparator.reverseOrder()).toList(),
                        tesorero != null && tesorero.getId().equals(filas.getFirst().id())))
                .sorted(Comparator
                        .comparing((DirigenteUnidadResponse d) -> !d.roles().contains("ROLE_RESPONSABLE_UNIDAD"))
                        .thenComparing(DirigenteUnidadResponse::nombre, porNombre))
                .toList();
    }

    @Transactional
    public void progresion(Long id, ProgresionRequest datos, Long operadorId, String rol) {
        Beneficiario beneficiario = editable(id, operadorId, rol);
        Patrulla patrulla = null;
        if (datos.patrullaId() != null) {
            patrulla = patrullaRepo.findById(datos.patrullaId())
                    .filter(p -> p.getUnidad().getId().equals(beneficiario.getUnidad().getId()))
                    .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "La patrulla no es de su unidad"));
        }
        String etapa = datos.etapa();
        if (etapa != null && !Etapas.esDe(beneficiario.getUnidad().getNombre(), etapa)) {
            throw error(HttpStatus.BAD_REQUEST, "La etapa no es de su unidad");
        }
        beneficiario.setPatrulla(patrulla);
        beneficiario.setEtapa(etapa);
        beneficiario.setFichaMedica(datos.fichaMedica());
        beneficiario.setAutorizaImagen(datos.autorizaImagen());
        registrar(operadorId, rol, "EDITAR_PROGRESION", "beneficiario " + id + ": patrulla " + datos.patrullaId()
                + ", etapa " + etapa + ", ficha médica " + siNo(datos.fichaMedica())
                + ", autoriza imagen " + siNo(datos.autorizaImagen()));
    }

    // Nombre y teléfono juntos; los dos vacíos lo borran
    @Transactional
    public void contacto(Long id, ContactoRequest datos, Long operadorId, String rol) {
        Beneficiario beneficiario = editable(id, operadorId, rol);
        String nombre = datos.nombre() == null ? "" : datos.nombre().strip();
        String telefono = datos.telefono() == null ? "" : datos.telefono().strip();
        if (nombre.isEmpty() != telefono.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El contacto lleva nombre y teléfono");
        }
        if (nombre.length() > 100) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre puede tener hasta 100 caracteres");
        }
        String celular = telefono.isEmpty() ? null : UsuarioService.normalizarTelefono(telefono);
        if (!telefono.isEmpty() && celular == null) {
            throw error(HttpStatus.BAD_REQUEST, "El teléfono no es un celular válido");
        }
        beneficiario.setContactoNombre(nombre.isEmpty() ? null : nombre);
        beneficiario.setContactoTelefono(celular);
        registrar(operadorId, rol, "EDITAR_CONTACTO", "beneficiario " + id);
    }

    // Unidad y después beneficiario. A un dirigente, ajeno e inexistente le responden igual
    private Beneficiario editable(Long id, Long operadorId, String rol) {
        Long unidadId = beneficiarioRepo.unidadDe(id).orElse(null);
        alcance.exigirCambio(unidadId, operadorId, rol);
        if (unidadId == null) {
            throw error(HttpStatus.NOT_FOUND, "El beneficiario no existe");
        }
        unidadRepo.findConBloqueoById(unidadId);
        return beneficiarioRepo.findConBloqueoById(id).orElseThrow();
    }

    private ListaResponse.Persona persona(ListaFila b, List<CobroColumnaFila> cobros, Map<Long, Boolean> pagados,
                                          BigDecimal atrasado, LocalDate hoy) {
        List<ListaResponse.Pago> pagos = cobros.stream()
                .filter(c -> c.unidad() == null || c.unidad().equals(b.unidad()))
                .map(c -> new ListaResponse.Pago(c.id(), pagados.get(c.id())))
                .toList();
        return new ListaResponse.Persona(b.id(), b.nombre(), b.unidad(), b.rut(), b.fechaNacimiento(),
                b.fechaNacimiento() == null ? null : Period.between(b.fechaNacimiento(), hoy).getYears(),
                b.direccion(),
                b.patrullaId() == null ? null : new ListaResponse.Patrulla(b.patrullaId(), b.patrulla(), b.color()),
                b.etapa(), Etapas.corresponde(b.unidad(), b.fechaNacimiento(), hoy),
                b.credencialesPagadas() > 0, b.fichaMedica(), b.autorizaImagen(),
                b.contactoNombre() == null ? null
                        : new ListaResponse.Contacto(b.contactoNombre(), b.contactoTelefono()),
                atrasado, pagos,
                !MisDatosService.completo(b.nombre(), b.rut(), b.fechaNacimiento(), b.nacionalidad(), b.genero()));
    }

    private void registrar(Long operadorId, String rol, String accion, String detalle) {
        registroService.registrar(usuarioRepo.getReferenceById(operadorId), rol, accion, detalle);
    }

    private String siNo(boolean valor) {
        return valor ? "sí" : "no";
    }

    private ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
