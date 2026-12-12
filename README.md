# Root — Crónicas del Bosque

Proyecto para registrar partidas de Root y consultar estadísticas de jugadores y facciones.

La base de desarrollo contiene React con TypeScript y Vite en `frontend/`, Spring Boot con Java 21 y Maven Wrapper en `backend/`, y PostgreSQL 17 en Docker Compose. El alcance y el estado de cada módulo se describen en [la arquitectura](Root_Arquitectura.md) y [el registro de progreso](progreso.md).

## Arranque local

Necesitas JDK 21, Node.js 20.19+ o 22.12+ dentro de sus respectivas ramas, npm y Docker Compose. El primer build descarga las dependencias.

Desde la raíz, crea la configuración local y levanta PostgreSQL:

```sh
cp .env.example .env
docker compose up -d --wait postgres
```

En una terminal desde la raíz, carga las variables y arranca Spring Boot:

```sh
set -a
. ./.env
set +a
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

En Windows, usa `mvnw.cmd` y carga las variables de `.env` en el entorno de la terminal o del IDE.

Al arrancar, Flyway aplica las migraciones de `backend/src/main/resources/db/migration/` y Hibernate valida el esquema resultante. En una base vacía se crean el esquema, los índices y las restricciones y se cargan los catálogos iniciales de mapas y facciones.

En otra terminal desde la raíz:

```sh
cd frontend
npm ci
npm run dev
```

Abre [el frontend local](http://localhost:5173). El inicio muestra las últimas partidas y las métricas de participación. Vite reenvía `/api` a Spring Boot en el puerto 8080. Comprueba el estado de la API y de su conexión a PostgreSQL con estos comandos.

```sh
curl --fail http://127.0.0.1:8080/api/v1/health
curl --fail http://localhost:5173/api/v1/health
```

Ambas solicitudes deben responder con estado `UP`. Si el puerto de PostgreSQL está ocupado, cambia `POSTGRES_PORT` en `.env` y vuelve a cargar sus variables antes de iniciar la API.

La consulta pública `GET /api/v1/catalogs` devuelve los mapas y las facciones activos, ordenados por nombre.

En **Historial**, los filtros de fecha, mapa, jugador y facción se conservan en la URL. El inicio y el historial solo incluyen partidas completadas. Las partidas anuladas y las notas administrativas se consultan en el panel protegido.

En **Jugadores** se puede buscar por alias, ordenar y abrir un perfil individual. Los perfiles se filtran por fecha y mapa y muestran solo las facciones que el jugador usó en las partidas elegibles. El promedio de puntuación indica cuántas partidas tenían puntos contabilizados.

En **Estadísticas**, los filtros de fecha, mapa y facción se conservan en la URL y se aplican a las métricas, los gráficos y las últimas partidas. Con una facción seleccionada, el resumen y la actividad mensual incluyen las partidas completas en las que participó. Su tasa de victoria se calcula por participación. Los gráficos disponen de tablas y la serie mensual abarca hasta 120 meses.

Para detener la base de datos y conservar su volumen, ejecuta `docker compose down` desde la raíz.

## Primera cuenta administrativa

Con PostgreSQL activo, usa Bash desde la raíz para cargar las variables de `.env`, compilar el backend y crear la cuenta.

```bash
set -a
. ./.env
set +a
(cd backend && ./mvnw verify)

read -r -p 'Usuario administrador: ' ROOTSTATS_ADMIN_USERNAME
read -r -s -p 'Contraseña: ' ROOTSTATS_ADMIN_PASSWORD
printf '\n'
ROOTSTATS_ADMIN_USERNAME="$ROOTSTATS_ADMIN_USERNAME" \
ROOTSTATS_ADMIN_PASSWORD="$ROOTSTATS_ADMIN_PASSWORD" \
  java -jar backend/target/root-chronicles-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev,bootstrap-admin
unset ROOTSTATS_ADMIN_USERNAME ROOTSTATS_ADMIN_PASSWORD
```

El usuario admite letras ASCII, dígitos, punto, guion y guion bajo, y empieza con una letra o un dígito. La contraseña debe tener al menos 12 caracteres y como máximo 72 bytes en UTF-8. El bootstrap ejecuta Flyway si hace falta, crea la primera cuenta con BCrypt y termina sin arrancar el servidor web. Si ya existe una cuenta administrativa, la operación falla.

Después, arranca el backend con el perfil `dev` y abre `/login` en el frontend. La sesión caduca tras 30 minutos de inactividad. Las rutas `/api/v1/admin/**` requieren el rol `ADMIN` y cada escritura necesita un token de `GET /api/v1/auth/csrf`. Los clientes deben solicitar un token actual después de entrar o salir de la sesión. Fuera de `dev`, las cookies requieren HTTPS.

## Registro de partidas

Desde **Administración**, crea los alias en **Jugadores** y revisa los mapas y facciones en **Catálogos**. En **Partidas**, pulsa **Registrar partida**, elige entre dos y seis participantes e indica el resultado. Si se desconoce la puntuación, elige **Desconocida**. Para dominación o coalición, elige **No contabilizada**.

El detalle administrativo permite editar resultados, consultar la auditoría o anular la partida con un motivo. Activa **Mostrar anuladas** en el listado para consultarlas. La fecha se valida según `APP_TIME_ZONE`, cuyo valor predeterminado es `America/Lima`.

## Validación

```sh
npm --prefix frontend ci
npm --prefix frontend run lint
npm --prefix frontend run build
(cd backend && ./mvnw verify)
docker compose --env-file .env.example config --quiet
```

El [workflow de GitHub Actions](.github/workflows/ci.yml) se ejecuta con cada push y pull request. Verifica la compilación, las sesiones, CSRF, la administración, el historial y los perfiles con PostgreSQL 17.

Para ejecutar también las pruebas de administración en local, arranca PostgreSQL según los pasos anteriores y ejecuta desde la raíz:

```sh
set -a
. ./.env
set +a
(cd backend && ROOTSTATS_DB_TESTS=true ./mvnw verify)
```

Las pruebas de administración y del esquema revierten las filas que crean o editan.

## Despliegue y operación

Consulta la [guía de operación](ops/README.md) para publicar mediante Compose con HTTPS, crear el administrador de producción y ensayar respaldos y restauraciones. El workflow de CI incluye la construcción de las imágenes y el recorrido de Playwright sobre una instalación aislada.
