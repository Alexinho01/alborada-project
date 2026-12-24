# Alborada

Aplicación web para gestionar beneficiarios, deudas y pagos. Por ahora existe solo el backend: Java 25, Spring Boot 4, PostgreSQL, Lombok y Maven.

## Correr

Necesita PostgreSQL con las bases `alborada_db` y `alborada_pruebas`.

```sh
sh mvnw spring-boot:run   # correr
```

Las pruebas usan otra base, `alborada_pruebas`, para no chocar con los datos de desarrollo:

```sh
DB_URL=jdbc:postgresql://localhost:5432/alborada_pruebas sh mvnw test
```

Una base creada antes del login necesita `ALTER TABLE usuarios ALTER COLUMN email DROP NOT NULL;`, porque Hibernate no quita esa restricción.

Una base creada antes de la inscripción con apoderado (HU014) necesita además pasar los apoderados a su tabla. Sin esto toda inscripción falla:

```sql
BEGIN;
CREATE TABLE IF NOT EXISTS beneficiarios_apoderados (
    beneficiario_id bigint NOT NULL REFERENCES beneficiarios (id),
    apoderado_id bigint NOT NULL REFERENCES usuarios (id),
    PRIMARY KEY (beneficiario_id, apoderado_id)
);
INSERT INTO beneficiarios_apoderados (beneficiario_id, apoderado_id)
    SELECT id, apoderado_id FROM beneficiarios ON CONFLICT DO NOTHING;
ALTER TABLE beneficiarios DROP COLUMN apoderado_id;
COMMIT;
```

## Variables de entorno

| Nombre | Para qué sirve |
| --- | --- |
| `DB_URL` | Dirección JDBC de la base. Si falta, usa `alborada_db` en `localhost:5432`. |
| `DB_USUARIO` | Usuario de la base. Si falta, `postgres`. |
| `DB_CONTRASENA` | Contraseña de la base. Obligatoria. |
| `ADMIN_CORREO` | Correo del primer administrador. |
| `APP_URL` | Dirección del frontend, con la que se arman los enlaces. Si falta, `http://localhost:5173`. |
| `COOKIE_SEGURA` | La cookie de sesión viaja solo por HTTPS. En local por HTTP hay que poner `false`. |

## Entrar la primera vez

1. Define `ADMIN_CORREO` y `COOKIE_SEGURA=false`, y corre la aplicación.
2. En el log aparece un enlace para crear la contraseña del administrador. Dura 48 horas y sirve una vez. Mientras no tenga contraseña, cada arranque escribe uno nuevo.
3. Como todavía no hay frontend, copia el `codigo` del enlace y envíalo a la API:

```sh
# Entrega la cookie XSRF-TOKEN (responde 401, es normal)
curl -c cookies.txt http://localhost:8080/api/sesion
TOKEN=$(awk '$6 == "XSRF-TOKEN" {print $7}' cookies.txt)

curl -b cookies.txt -H "X-XSRF-TOKEN: $TOKEN" -H 'Content-Type: application/json' \
  -d '{"codigo": "<codigo>", "contrasena": "<tu contraseña>"}' \
  http://localhost:8080/api/contrasena
```

Después se entra con `POST /api/sesion` y `{"usuario": "<correo o teléfono>", "contrasena": "<tu contraseña>"}`, con las mismas cookies y encabezado.
