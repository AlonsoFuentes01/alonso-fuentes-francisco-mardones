# Reservas de espacios de la Escuela Escritora Marcela Paz

Proyecto académico de Duoc UC para DSY1105, Desarrollo de Aplicaciones Móviles. El caso 005D describe una escuela de San Bernardo que coordina el uso de sus espacios por mensajes o solicitudes verbales. Sin un registro común, la disponibilidad es difícil de consultar y pueden producirse reservas superpuestas.

La aplicación centraliza el catálogo, los horarios ocupados y el estado de las solicitudes. El personal autorizado puede reservar para un curso o grupo. Inspectoría puede revisar, aceptar o rechazar solicitudes y consultar el historial. El catálogo, las capacidades, las cuentas y las pruebas de esta entrega usan datos ficticios.

## Integrantes

- Alonso Fuentes
- Francisco Mardones

## Arquitectura

- **Android** usa Kotlin, Jetpack Compose, Material 3 y Retrofit. Conserva las pestañas Registrarse e Iniciar sesión, la bienvenida y el menú de Gestión de perfil. Consume los dos servicios Spring Boot y consulta las condiciones actuales de Santiago en Open-Meteo para apoyar la planificación de actividades en el huerto.
- **Usuarios** registra cuentas solicitantes con correos ficticios @escuela.cl y un respaldo docente de ejemplo en PDF o Word, permite actualizar la contraseña y emite tokens con la identidad y el rol asociado. Las cuentas se almacenan en la tabla `cuentas_reservas` con contraseñas derivadas mediante PBKDF2. Las cuentas de demostración son `docente` e `inspector`. Sus claves se definen por variables de entorno. El token dura una hora y las sesiones se mantienen en memoria.
- **Reservas** usa Spring Boot, Spring Security y Spring Data JPA. Consulta la sesión en el servicio de usuarios en cada operación de la API de reservas. El perfil solicitante ve sus propias solicitudes e Inspectoría ve todas. PostgreSQL almacena el catálogo y las reservas.

| Repositorio | Responsabilidad |
| --- | --- |
| [Android](https://github.com/AlonsoFuentes01/alonso-fuentes-francisco-mardones/tree/main) | Aplicación móvil y configuración de compilación |
| [Usuarios](https://github.com/AlonsoFuentes01/mpaz-usuarios-service/tree/codex/reservas-eft) | Inicio de sesión y comprobación del perfil |
| [Reservas](https://github.com/AlonsoFuentes01/mpaz-ticket-service/tree/codex/reservas-eft) | Catálogo, disponibilidad y resolución de reservas |

## Datos y reglas de negocio

La tabla `espacios_compartidos` contiene un identificador, nombre y capacidad. El catálogo inicial incluye dos laboratorios, biblioteca, sala sensorial, CIEMP, sala de reuniones y huerto. La tabla `reservas_espacios` guarda espacio, fecha, inicio, término, solicitante, actividad, grupo, cantidad de participantes, estado, justificación, inspector y marcas de tiempo.

El servicio exige al menos un día hábil de anticipación en la zona `America/Santiago`. Para el MVP, los días hábiles son de lunes a viernes. La hora de término debe ser posterior a la de inicio y la cantidad de asistentes debe ser positiva y compatible con la capacidad. Las reservas pendientes y aceptadas ocupan el intervalo. Un rechazo libera el horario y requiere justificación. Los intervalos contiguos se permiten si el término de uno coincide con el inicio del otro. El backend bloquea la fila del espacio durante el alta para evitar que solicitudes simultáneas creen reservas superpuestas.

## API REST

| Método y ruta | Uso |
| --- | --- |
| `POST /api/sesiones` | Recibe `usuario` y `clave`. Devuelve un token y el perfil |
| `POST /api/sesiones/registro` | Registra una cuenta ficticia solicitante mediante multipart con `usuario`, `clave` y `documento` |
| `POST /api/sesiones/actual/clave` | Cambia la contraseña después de validar la sesión y la contraseña actual |
| `GET /api/sesiones/actual` | Devuelve la identidad asociada al token |
| `GET /api/reservas/espacios` | Consulta catálogo y capacidades |
| `GET /api/reservas/espacios/{id}/ocupados?fecha=AAAA-MM-DD` | Consulta intervalos ocupados del espacio |
| `GET /api/reservas` | Lista solicitudes visibles según el rol |
| `POST /api/reservas` | Crea una solicitud pendiente como solicitante |
| `POST /api/reservas/{id}/decision` | Acepta o rechaza una solicitud como inspector |

Las operaciones autenticadas reciben el encabezado `Authorization: Bearer <token>`. El alta recibe `espacioId`, `fecha`, `inicio`, `termino`, `actividad`, `grupo` y `participantes`. La decisión recibe `aceptada` y `justificacion`. El servicio devuelve, entre otros, HTTP 400 para datos inválidos, 401 para sesión inválida, 403 para un perfil no autorizado y 409 para superposición o una solicitud ya resuelta.

El registro pide un PDF, DOC o DOCX de hasta 5 MB. El servicio comprueba el tamaño, la extensión y la cabecera del archivo, y descarta el contenido después de procesar la solicitud. Para el MVP, se usa un documento ficticio y la acreditación docente queda fuera de este flujo.

La consulta de clima utiliza `GET https://api.open-meteo.com/v1/forecast` con latitud, longitud y las variables `temperature_2m` y `wind_speed_10m`. Si la consulta falla, la app informa que el clima no está disponible y permite continuar.

## Ejecutar la entrega

1. Descarga la app Android desde `main` y los dos microservicios desde `codex/reservas-eft`. Usa las versiones de Gradle de sus wrappers. Los servicios usan una toolchain Java 21 y el proyecto móvil compila con Android SDK 37.
2. En el servicio de usuarios establece `SERVER_PORT=8081`, `MPAZ_RESERVAS_DOCENTE_CLAVE` y `MPAZ_RESERVAS_INSPECTOR_CLAVE` con valores de demostración. Ejecuta `./gradlew bootRun` o `gradlew.bat bootRun` en Windows.
3. En el servicio de reservas establece `PORT=8080`, `MPAZ_USUARIOS_URL=http://localhost:8081` y configura una base PostgreSQL de prueba con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. Para inicializar el esquema de demostración, establece `SPRING_JPA_HIBERNATE_DDL_AUTO=update`. Inicia el servicio con `bootRun`.
4. Ejecuta Android desde Android Studio. La configuración predeterminada del emulador apunta a `http://10.0.2.2:8081/` y `http://10.0.2.2:8080/`. Para servicios accesibles por HTTPS, establece `-PmpazUsuariosUrl=…` y `-PmpazReservasUrl=…` al compilar.

### APK firmado para Render

Descarga [MPAZ-reservas-render-release.apk](https://github.com/AlonsoFuentes01/alonso-fuentes-francisco-mardones/releases/download/entrega-parcial-4/MPAZ-reservas-render-release.apk) e instálalo en un dispositivo Android compatible. El APK se conecta a los servicios públicos y se comprobó en el emulador.

| Servicio | URL |
| --- | --- |
| Usuarios | `https://mpaz-usuarios-service-x1mo.onrender.com/` |
| Reservas | `https://mpaz-ticket-service.onrender.com/` |

### Compilación y firma

Para compilar la variante release con los servicios desplegados, ejecuta en Windows:

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease "-PmpazUsuariosUrl=https://mpaz-usuarios-service-x1mo.onrender.com/" "-PmpazReservasUrl=https://mpaz-ticket-service.onrender.com/"
```

Gradle genera `app/build/outputs/apk/release/app-release-unsigned.apk`. La firma del APK de entrega se aplicó con `apksigner sign` y se comprobó con `apksigner verify --verbose --print-certs`. El almacén `mpaz-evaluacion.jks` contiene la misma clave de evaluación que se usó para la firma. La captura muestra que la huella del certificado del APK coincide con la del JKS.

![Captura de la verificación de firma del APK y de la coincidencia con el certificado del JKS](docs/evidencia-firma-mpaz.jpg)

## Resultados de esta entrega

| Comprobación | Resultado |
| --- | --- |
| Pruebas Android | 13 aprobadas |
| Pruebas del servicio de usuarios | 9 aprobadas con Gradle |
| Pruebas del servicio de reservas | 23 aprobadas con Gradle |
| Flujo local de microservicios | Verificados registro con adjunto obligatorio, rechazo de formatos inválidos, cambio de contraseña, inicio de sesión, permisos, catálogo, horarios ocupados, creación, rechazo por superposición, rechazo justificado y aceptación |
| PostgreSQL de prueba | La reserva aceptada seguía disponible después de reiniciar el servicio |
| Open-Meteo | Temperatura y viento visibles en la pantalla de solicitud del APK instalado |
| APK de evaluación | Compilación release validada con Lint y firma APK v3 comprobada con `apksigner` |

## Alcance pendiente

La demostración cubre catálogo, disponibilidad básica, solicitud, revisión y trazabilidad. El caso completo contempla además administración de espacios, bloqueos, calendario general, feriados, cancelaciones, finalización y notificaciones internas. La entrega usa los microservicios desplegados en Render y la app Android disponible en este repositorio.
