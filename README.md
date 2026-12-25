# Alborada

Aplicación web para gestionar beneficiarios, deudas y pagos. El backend usa Java 25, Spring Boot 4, PostgreSQL, Lombok y Maven. Las pantallas están en `frontend/`, con React 19, Vite, TypeScript y Astryx.

## Correr

Necesita PostgreSQL con las bases `alborada_db` y `alborada_pruebas`.

```sh
sh mvnw spring-boot:run   # correr
```

Las pruebas usan otra base, `alborada_pruebas`, para no chocar con los datos de desarrollo:

```sh
DB_URL=jdbc:postgresql://localhost:5432/alborada_pruebas sh mvnw test
```

Mientras no haya datos reales, una base creada con una versión anterior se borra y se vuelve a crear: Hibernate no hace todos los cambios sobre tablas que ya existen.

## Frontend

Con el backend corriendo y `COOKIE_SEGURA=false`:

```sh
cd frontend
npm install
npm run dev     # http://localhost:5173
npm run build   # revisa los tipos y compila
```

Vite envía `/api` a `http://localhost:8080`. Para usar otro backend, define `API_URL`.

## Variables de entorno

| Nombre | Para qué sirve |
| --- | --- |
| `DB_URL` | Dirección JDBC de la base. Si falta, usa `alborada_db` en `localhost:5432`. |
| `DB_USUARIO` | Usuario de la base. Si falta, `postgres`. |
| `DB_CONTRASENA` | Contraseña de la base. Obligatoria. |
| `ADMIN_CORREO` | Correo del primer administrador. |
| `APP_URL` | Dirección del frontend, con la que se arman los enlaces. Si falta, `http://localhost:5173`. |
| `COOKIE_SEGURA` | La cookie de sesión viaja solo por HTTPS. En local por HTTP hay que poner `false`. |
| `CORREO_SERVIDOR` | Servidor SMTP. Si falta, no se envían correos y el enlace se copia o se manda por WhatsApp. |
| `CORREO_PUERTO` | Puerto SMTP. Si falta, `587`. La conexión exige STARTTLS. |
| `CORREO_USUARIO` | Usuario del servidor SMTP. |
| `CORREO_CLAVE` | Clave del servidor SMTP. |
| `CORREO_REMITENTE` | Quién envía. Si falta, `noresponder@ggsalborada.cl`. |

## Entrar la primera vez

1. Define `ADMIN_CORREO` y `COOKIE_SEGURA=false`, y corre la aplicación.
2. En el log aparece un enlace para crear la contraseña del administrador. Dura 48 horas y sirve una vez. Mientras no tenga contraseña, cada arranque escribe uno nuevo.
3. Abre el enlace con el frontend corriendo. Sin frontend, copia el `codigo` del enlace y envíalo a la API:

```sh
# Entrega la cookie XSRF-TOKEN (responde 401, es normal)
curl -c cookies.txt http://localhost:8080/api/sesion
TOKEN=$(awk '$6 == "XSRF-TOKEN" {print $7}' cookies.txt)

curl -b cookies.txt -H "X-XSRF-TOKEN: $TOKEN" -H 'Content-Type: application/json' \
  -d '{"codigo": "<codigo>", "contrasena": "<tu contraseña>"}' \
  http://localhost:8080/api/contrasena
```

Después se entra con `POST /api/sesion` y `{"usuario": "<correo o teléfono>", "contrasena": "<tu contraseña>"}`, con las mismas cookies y encabezado.
