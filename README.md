# CRUD-Test

## Características principales

### 1. Registro y gestión de usuarios

- **Registro de usuario:** Permite crear usuarios nuevos utilizando un DTO de autenticación, asignando roles y planes por defecto.
- **Completar registro:** Los usuarios pueden completar su perfil posteriormente, pasando de estado `PENDING` a `ACTIVE`, utilizando un flujo de token parcial que expira en 15 minutos.
- **Manejo de estados:** Implementa validaciones para la transición de estados y desactivación de usuarios.

### 2. Autenticación y seguridad

- **Autenticación JWT:** Emite tokens JWT firmados de dos tipos (claim `typ`): de acceso (1 h) y parciales (15 min, solo para completar el registro).
- **Validación de token:** Verifica firma, emisor, expiración y tipo. Un token parcial no autentica ninguna ruta protegida.
- **Solo cuentas activas:** un usuario `PENDING` o desactivado no puede iniciar sesión ni usar un token emitido antes.
- **Cada usuario modifica solo su cuenta:** renombrar o desactivar otra cuenta exige rol de administrador.
- **CORS configurado:** Permite solicitudes desde `http://localhost:3000` y métodos `GET`, `POST`, `PUT`, `DELETE`.

### 3. Manejo de tokens parciales

- **Flujo seguro para nuevos registros:** Los nuevos usuarios reciben un token parcial de corta duración que debe ser validado y consumido antes de activar su cuenta.
- **Prevención de uso múltiple:** Los tokens parciales son de un solo uso y se eliminan/invalidan si expiran o se usan.

### 4. Pruebas automatizadas

- **Flujo de seguridad de punta a punta:** `SecurityFlowIntegrationTest` recorre registro, activación, login y desactivación contra MySQL real y comprueba cada garantía de la sección anterior.
- **Cobertura de repositorios:** Se incluyen pruebas para el repositorio de tokens parciales, cubriendo casos de éxito y fallos.
- **Configuración de entorno de pruebas:** Uso de perfiles y bases de datos específicas para testing, asegurando entornos aislados.

### 5. Arquitectura y tecnologías

- **Spring Boot y Spring Data JPA**
- **MapStruct para mapeos entre DTOs y entidades**
- **JWT (JSON Web Token) para autenticación**
- **Transacciones y validaciones con anotaciones estándar de Spring**

## Estructura general del proyecto

- `module/auth/`: Servicios y utilidades para generación y validación de tokens.
- `module/user/`: Lógica de negocio para registro, cambio de estado, y gestión de usuarios.
- `infra/security/`: Configuración de seguridad y CORS.
- `test/`: Pruebas unitarias y de integración para los módulos críticos.

## Instalación y ejecución

1. **Clona el repositorio**
   ```bash
   git clone https://github.com/YmidOrtega/CRUD-Test.git
   cd CRUD-Test
   ```
2. **Configura tus variables de entorno**
   ```bash
   export DB_HOST=localhost:3306
   export DB_MSQL_USERNAME=...
   export DB_MSQL_PASSWORD=...
   export JWT_SECRET=...   # mínimo 32 caracteres; sin ella la app no arranca
   ```
3. **Ejecuta la aplicación**
   ```bash
   ./mvnw spring-boot:run
   ```
4. **Ejecuta pruebas**
   ```bash
   ./mvnw test
   ```

## Uso de la API

- **Registro de usuario:** `POST /register` → devuelve el token parcial
- **Completar registro:** `POST /complete-registration` (con el token parcial)
- **Autenticación y obtención de token:** `POST /login`
- **Listar usuarios activos:** `GET /`
- **Cambiar nombre de usuario:** `PUT /` (propia cuenta o admin)
- **Obtener información de un usuario:** `GET /{id}` (admin)
- **Desactivar usuario:** `DELETE /{id}` (propia cuenta o admin)

## Consideraciones de seguridad

- La clave JWT se lee de la variable de entorno `JWT_SECRET`; la aplicación no arranca sin ella.
- Los tokens parciales son de un solo uso: se registran en base de datos y un bloqueo optimista (`@Version`) impide que dos peticiones simultáneas consuman el mismo token.

## Futuras extensiones

- Internacionalización y ampliación de CORS.
- Flujos avanzados de recuperación de contraseña y gestión de roles.

---

Desarrollado por [Ymid Ortega](https://github.com/YmidOrtega)
