# Operación de RootStats

## Preparar una publicación

La instalación de una sola máquina usa Caddy para servir React y pasar las solicitudes de API a Spring. PostgreSQL se conecta por la red interna de Compose. Solo Caddy publica puertos. En GitHub Actions, el job de publicación construye la imagen desde el mismo JAR que pasó las pruebas de integración.

Necesitas Docker Compose, JDK 21 para compilar fuera de CI y un dominio con DNS apuntando al servidor. Abre TCP 80 y 443 para que Caddy pueda obtener y renovar el certificado. El entorno de prueba usa `localhost` y la autoridad local de Caddy.

Desde la raíz, prepara la configuración una vez. Sustituye el dominio de ejemplo en `.env.release`. Genera el secreto al instalar PostgreSQL por primera vez y conserva el archivo para los despliegues siguientes.

```bash
cp .env.release.example .env.release
install -d -m 0700 .secrets
(umask 077; set -o noclobber; openssl rand -hex 32 | tr -d '\n' > .secrets/postgres-password)
chmod 0444 .secrets/postgres-password
```

El directorio `.secrets` de modo 0700 restringe el acceso en el host. El modo 0444 del archivo permite que los procesos de PostgreSQL y Spring lo lean al montarlo en sus contenedores. Si PostgreSQL ya está inicializado, rotar la contraseña exige actualizar el rol y el archivo de manera coordinada.

Compila la revisión aprobada en CI o coloca su JAR verificado en `backend/target/`. Usa el mismo proyecto de Compose en cada actualización para conservar los volúmenes.

```bash
(cd backend && ./mvnw --batch-mode verify)
export ROOTSTATS_REVISION=$(git rev-parse HEAD)
compose=(docker compose -p rootstats-release --env-file .env.release -f compose.release.yml)
"${compose[@]}" up -d --build --wait --wait-timeout 180
"${compose[@]}" ps
```

Flyway aplica las migraciones antes de que el backend supere su comprobación de salud. En una instalación nueva, Caddy espera esa comprobación antes de iniciar. En una actualización, revisa primero las migraciones y restaura un respaldo en un entorno de ensayo. Si hay una ventana de mantenimiento, puedes detener `web` antes de actualizar y volver a levantar el entorno con el comando anterior.

Para la primera cuenta administrativa, ejecuta una vez en Bash:

```bash
(
  set -e
  read -r -p 'Usuario administrador: ' ROOTSTATS_ADMIN_USERNAME
  read -rs -p 'Contraseña (mínimo 12 caracteres): ' ROOTSTATS_ADMIN_PASSWORD
  printf '\n'
  export ROOTSTATS_ADMIN_USERNAME ROOTSTATS_ADMIN_PASSWORD
  docker compose -p rootstats-release --env-file .env.release -f compose.release.yml run --rm -T \
    -e ROOTSTATS_ADMIN_USERNAME -e ROOTSTATS_ADMIN_PASSWORD backend --spring.profiles.active=bootstrap-admin
)
```

Comprueba `/api/v1/health`, `/api/v1/home`, el acceso a `/login` y la apertura directa de un perfil. Revisa `docker compose … logs --tail=100 backend web` si la API o el certificado fallan. Conserva la revisión desplegada y la anterior. Si una migración cambió el esquema, evalúa compatibilidad o una restauración antes de volver a la imagen anterior.

## Respaldos y recuperación

`ops/database.sh backup` genera un archivo de formato personalizado con permisos privados y lo publica en el directorio indicado cuando termina `pg_dump`. `verify` restaura en una base temporal del mismo PostgreSQL, informa la versión de esquema y el número de cuentas, jugadores y partidas, y elimina esa base de ensayo al terminar.

```bash
archive=$(ops/database.sh backup)
ops/database.sh verify "$archive"
```

Programa el respaldo diario con el planificador del servidor. Cifra cada archivo antes de copiarlo al almacenamiento externo y configura allí una retención inicial de 14 días. Ejecuta una restauración de ensayo ante cambios de esquema importantes y tras instalar el almacenamiento externo. Supervisa la antigüedad del último respaldo, el espacio disponible, el estado HTTPS de `/api/v1/health` y las respuestas 5xx del proxy. El objetivo es perder como máximo 24 horas de datos y recuperar el servicio en cuatro horas.

Si usas `age` y el almacenamiento externo está montado en el servidor, el trabajo diario puede cifrar el archivo con la clave pública de recuperación y copiarlo al destino. Guarda la clave privada fuera del servidor.

```bash
archive=$(ops/database.sh backup)
age -r "$BACKUP_RECIPIENT" -o "$archive.age" "$archive"
install -m 0600 "$archive.age" "$BACKUP_DESTINATION/"
```

Para recuperar el servicio tras una pérdida, usa un proyecto de Compose nuevo y un archivo `.env.release` propio que apunte a sus secretos y puertos. Arranca solo `postgres` con `up -d --wait postgres`. Restaura en esa base recién creada:

```bash
recovery=(docker compose -p rootstats-recovery --env-file .env.release.recovery -f compose.release.yml)
"${recovery[@]}" exec -T postgres sh -ec \
  'exec pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --single-transaction --no-owner --no-privileges' \
  < "$archive"
```

Arranca la revisión de la aplicación correspondiente, comprueba salud, login y los recuentos de los datos recuperados. Cambia el tráfico cuando las comprobaciones sean satisfactorias. Conserva el volumen anterior cuando esté disponible.

## Ensayo de rendimiento

En un proyecto de ensayo vacío, configura `POSTGRES_DB=rootstats_benchmark` al iniciar los contenedores. Carga la muestra sintética de 10 000 partidas una vez y ejecuta la medición contra ese entorno. El cliente usa diez solicitudes concurrentes y devuelve error si alguna ruta supera el p95 previsto. Para el certificado local, proporciona la CA de Caddy con `NODE_EXTRA_CA_CERTS`.

```bash
benchmark_compose=(docker compose -p rootstats-benchmark --env-file .env.release.benchmark -f compose.release.yml)
"${benchmark_compose[@]}" exec -T postgres sh -ec \
  'exec psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
  < backend/src/test/sql/benchmark.sql
NODE_EXTRA_CA_CERTS=/ruta/a/la-ca-local.crt node ops/benchmark.mjs https://localhost:18443
```
