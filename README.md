# cd2026mnd1g2 (guía rápida)

## Plan aplicado

Plan aprobado el 30-11-2026: reutilizar `USERS`, `WORKERS`, `SERVICE_REQUESTS.WORKER_ID`, `ROLES` y `USER_ROLES`; asignar tareas desde un panel protegido por `ROLE_ADMIN`; conservar las acciones de trabajadores eliminando únicamente la autoasignación; y sustituir el polling de stock por eventos SSE emitidos tras confirmar la transacción. No se han añadido tablas.

Plan aplicado (funcionalidad de órdenes a proveedores, aprobado por el usuario): (1) persistir cuentas vinculadas a proveedores, órdenes y líneas mediante `V23`; (2) reutilizar autenticación existente y BCrypt, crear cuentas solo desde administración y limitar el acceso de proveedor a sus propias órdenes; (3) mantener necesidades y pedidos conectados al backend y documentar el contrato OpenAPI; (4) añadir pruebas de contrato frontend y pasos de validación. Cada orden tiene un proveedor, comienza en `Pendiente` con fecha y hora automáticas, solo admite cantidades enteras positivas y productos vinculados a ese proveedor. Un producto no puede estar en más de una orden activa. El proveedor solo modifica estado y fecha de entrega de sus órdenes hasta que se reciben o cancelan. La recepción no cambia automáticamente el inventario.

Plan aplicado (pase de cierre aprobado): integrar creación, provisión de cuentas y consulta de pedidos en la pestaña **Stock > Proveedores** existente; conservar **Mis pedidos** para cuentas de proveedor; persistir la hora en `V24` como timestamp y asegurar por claves foráneas compuestas que las líneas pertenecen al proveedor del pedido y al vínculo producto-proveedor.

Plan aplicado (correcciones y simplificación de pedidos, aprobado por el usuario): mostrar la ficha y los pedidos como expansiones de la fila de proveedor; gestionar el nombre de usuario desde la ficha con lectura administrativa sin exponer la contraseña; reparar identidades de pedido cero y reiniciar la secuencia; migrar estados existentes a Pendiente, Aceptado, Enviado, Recibido y Cancelado mediante `V25`, conservando fechas, productos y cantidades.

Este proyecto es una base completa con **backend Java (Spring Boot)**, **frontend Angular** y **base de datos**.  
La idea es que puedas arrancarlo, probarlo y entender la estructura sin necesitar experiencia avanzada.


- Iniciar sesión desde frontend.
- Consumir una API REST de usuarios (`/api/users`).
- Probar endpoints desde Swagger.
- Trabajar con 3 modos de ejecución del backend: `v`, `p`, `sp`.
- Usar una base en memoria, una base local persistente o PostgreSQL.


| Módulo/carpeta | Qué contiene |
|---|---|
| `cd2026mnd1g2-api` | Contratos: DTOs e interfaces de servicio (qué se expone). |
| `cd2026mnd1g2-model` | Lógica de negocio, entidades JPA y repositorios (cómo se guarda y valida). |
| `cd2026mnd1g2-ws` | Controladores REST y seguridad (endpoints HTTP y control de acceso). |
| `cd2026mnd1g2-openapi` | Especificación OpenAPI (`openapi.yaml` y `openapi-copilot.yaml`). |
| `cd2026mnd1g2-boot` | Arranque Spring Boot, configuración por perfiles y migraciones de base de datos. |
| `cd2026mnd1g2-frontend` | Aplicación Angular (login + pantalla privada + llamadas al backend). |
| `.run` | Lanzadores preparados para IntelliJ (`V`, `P`, `SP` y `DB`). |
| `.github/copilot-instructions.md` | Reglas del proyecto para asistente/copilot (fuente de verdad). |


Estas son las versiones que se utilizaron en este proyecto:

| Herramienta | Versión |
|---|---|
| Node.js | `23.6.0` |
| npm | `10.9.2` |
| Maven | `3.9.10` |
| Java | `25.0.4.1` (Eclipse Adoptium) |
| Angular CLI | `19.2.27` |

> Importante sobre Node.js: Angular CLI marca `23.6.0` como **Unsupported**, por no ser una versión LTS.


- Usa base **en memoria** (no guarda datos al cerrar).
- Es el más simple para practicar.

**En IntelliJ**
1. Ejecuta `V - cd2026mnd1g2Application`.

**Alternativa Maven**
```bash
mvn -pl cd2026mnd1g2-boot spring-boot:run -Dspring-boot.run.profiles=v
```

---

- Usa HSQLDB en archivo local (`.local/hsqldb/appdb`), así los datos **se conservan**.
- Necesita **arrancar la base de datos antes** que el backend.
- Puedes consultar la BD desde la consola H2 del navegador, pero para trabajo más cómodo normalmente también se usan clientes externos como **DBeaver**.

**En IntelliJ (orden obligatorio)**
1. Ejecuta `DB - HSQLDB Server`.
2. Ejecuta `P - cd2026mnd1g2Application`.

**Alternativa Maven (dos terminales)**
Terminal 1 (BD):
```bash
mvn -pl cd2026mnd1g2-boot -Prun_database validate exec:java
```
Terminal 2 (backend):
```bash
mvn -pl cd2026mnd1g2-boot -Prun_app_p spring-boot:run
```

---

- Usa PostgreSQL en `localhost:5432`, base `appdb`.
**En IntelliJ**
1. Asegúrate de tener PostgreSQL levantado con esa base.
2. Ejecuta `SP - cd2026mnd1g2Application`.

**Alternativa Maven**
```bash
mvn -pl cd2026mnd1g2-boot spring-boot:run -Dspring-boot.run.profiles=sp
```


| Uso | URL |
|---|---|
| Backend (base) | `http://localhost:8080` |
| Swagger UI | `http://localhost:8080/swagger-ui/index.html` |
| OpenAPI automática | `http://localhost:8080/v3/api-docs` |
| OpenAPI Copilot (manual) | `http://localhost:8080/openapi-copilot.yaml` |
| Consola H2 (navegador) | `http://localhost:8080/h2-console` |

> La consola web de BD incluida en el proyecto es la de H2 (`/h2-console`) y funciona bien para pruebas rápidas.  
> Aun así, para consultas más largas, filtros, exportaciones y manejo avanzado, lo habitual es usar un cliente externo.
> - En modo `p` (HSQLDB persistente): Suele resultar más práctico usar herramientas externas como **DBeaver**.
> - En modo `sp` (PostgreSQL): Normalmente se utiliza **pgAdmin** o **DBeaver**.


Abre una terminal en `cd2026mnd1g2-frontend` y ejecuta:

```bash
npm install
npm start
```

Luego abre:

```text
http://localhost:4200
```

Notas útiles:
- El frontend tiene proxy configurado: las llamadas a `/api` se redirigen a `http://localhost:8080`.
- Si backend no está levantado, el login mostrará error de conexión.


En el arranque se crea un usuario admin:
- usuario: `admin`
- contraseña: `admin1234`

Las cuentas de proveedor no se crean mediante registro público ni se incluyen con contraseñas de demostración. Si aún no existen los tres proveedores demo, el administrador primero los registra en **Stock > Proveedores** y vincula sus productos. Para dar acceso a cada uno, pulsa **Ver pedido** en la fila correspondiente, completa **Acceso del proveedor** y guarda un nombre de usuario y una contraseña inicial propia (mínimo 8 caracteres). Puede repetir el proceso para restablecer las credenciales; la contraseña se almacena con BCrypt y nunca se devuelve en consultas. El administrador debe entregar usuario y contraseña al proveedor por un canal seguro; no hay credenciales demo predefinidas.

El proveedor inicia sesión desde la pantalla habitual con esas credenciales. La opción **Mis pedidos** muestra únicamente las órdenes de compra de la cuenta autenticada y permite consultar su detalle y actualizar el estado/fecha de entrega mientras el pedido no esté recibido ni cancelado. La administración crea pedidos desde la expansión **Ver pedido** de la fila del proveedor en **Stock > Proveedores**; la tabla **PEDIDOS REALIZADOS** permite revisar los pedidos y abrir su detalle.

La migración `V11__SeedDemoWorkers` crea de forma idempotente estas cuentas de demostración:
- `Laura Méndez` / `worker1234`
- `Daniel Rodríguez` / `worker1234`
- `Sofía Castro` / `worker1234`

Los nombres completos son sus nombres de usuario, ya que el esquema actual no almacena un nombre visible independiente. Las contraseñas se persisten con BCrypt. Solo el administrador puede asignar o reasignar solicitudes.

Al iniciar sesión, cada trabajador accede únicamente a Trabajadores y Stock; su perfil y sus tareas se identifican a partir del usuario autenticado. El administrador mantiene acceso a Cliente, Trabajadores, Stock y su panel, y puede seleccionar cualquier trabajador para consultar sus tareas.

La pestaña Stock recibe cambios mediante Server-Sent Events después de confirmar operaciones de inventario; no realiza consultas periódicas.

En una tarea consumible, el trabajador puede registrar por separado las unidades entregadas/consumidas y las desechadas. La suma debe coincidir con la cantidad solicitada para finalizar la tarea; si no se registran movimientos explícitos, se conserva el descuento automático existente.


1. Arranca backend en modo `v`.
2. Arranca frontend (`npm start`).
3. Entra en `http://localhost:4200` con `admin / admin1234`.
4. Revisa Swagger en `http://localhost:8080/swagger-ui/index.html`.

### Validación manual de órdenes a proveedores

1. Inicia sesión como administrador, registra proveedores y vincula productos a cada uno en la sección Stock.
2. En **Stock > Proveedores**, abre **Ver pedido** para cada proveedor demo y crea sus credenciales. Cierra sesión y prueba el acceso de proveedor con las credenciales entregadas.
3. En la fila del proveedor, revisa los productos vinculados cuyo stock total está por debajo del mínimo y crea un pedido con cantidades enteras positivas. Comprueba el pedido en **PEDIDOS REALIZADOS** y abre su detalle.
4. Comprueba que la orden queda en `Enviado`, que el servidor asigna automáticamente la fecha y hora y que un producto ya incluido en un pedido activo queda excluido de nuevas órdenes.
5. Inicia sesión con la cuenta del proveedor: verifica que solo muestra sus órdenes, actualiza el estado/fecha y confirma que no puede cambiar líneas ni órdenes ajenas. Tras marcarla `Recibido` o `Cancelado`, comprueba que ya no se puede modificar.
6. Actualiza la pantalla o vuelve a iniciar sesión para comprobar la persistencia. La creación y recepción de órdenes no alteran las cantidades de stock.


En la raíz del proyecto:

```bash
mvn compile
mvn test-compile
```


El proyecto incluye reglas específicas en:

```text
.github/copilot-instructions.md
```

Ahí se define, entre otras cosas:
- estructura esperada de módulos
- convenciones de código/documentación
- cómo mantener los ficheros de openapi
- reglas de ejecución en terminal para el equipo
