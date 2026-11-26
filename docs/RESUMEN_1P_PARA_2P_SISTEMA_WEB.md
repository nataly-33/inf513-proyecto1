# Resumen Maestro 1P ➔ 2P: Guía de Arquitectura, Base de Datos y Reglas de Negocio
### CRM Educativo UNEXO | INF513 - Tecnología Web | Grupo 05 SC
**Docente:** Msc. Ing. Evans Balcázar Veizaga  
**Equipo:** Nataly (Líder / Dev A), Nicol (Dev B), Jael (Dev C)

---

## 🎯 Objetivo de este Documento

Este documento consolida **todo el conocimiento técnico, decisiones arquitectónicas, esquema físico de base de datos, relaciones UML corregidas y reglas de negocio validadas** durante el 1er Parcial (Arquitectura *Email-Driven*). Su propósito es servir de **puente y guía definitiva para el 2do Parcial (Sistema Web)**, asegurando consistencia total con la base de datos PostgreSQL de cátedra y evitando los errores comunes observados por el docente.

---

## 🏛️ 1. Análisis Crítico: ¿Se deben añadir las 8 tablas por defecto de Laravel?

### ⚠️ La advertencia del Ing. Evans Balcázar:
> *"No quiero tablas extras de frameworks que estén vacías y que no aporten a la lógica del negocio."*

### Diagnóstico de las tablas por defecto de Laravel:
Cuando se instala un proyecto nuevo de Laravel, por defecto genera migraciones para:
1. `users` (Conflicto directo con nuestra tabla `usuarios`)
2. `password_resets` / `password_reset_tokens`
3. `failed_jobs` (Para colas asíncronas no utilizadas)
4. `personal_access_tokens` (Laravel Sanctum)
5. `sessions` (Si la sesión se guarda en BD)
6. `cache` / `cache_locks` (Si el caché usa BD)
7. `jobs` / `job_batches` (Si se usan colas en BD)
8. `migrations` (Control interno de Laravel)

### 💡 Veredicto y Solución Técnica para el 2P:
**NO ES NECESARIO NI RECOMENDABLE INCLUIRLAS EN LA BASE DE DATOS DE NEGOCIO.**
Si el Ing. Balcázar ve esas tablas en el Diagrama Entidad-Relación (DER) o en PostgreSQL, bajará puntos porque ensucian el modelo conceptual.

#### ¿Cómo configurar Laravel para que NO necesite esas tablas?:
1. **Manejo de Sesiones y Caché por Archivos (Sin BD):**
   En el archivo `.env` de Laravel, configurar:
   ```ini
   SESSION_DRIVER=file
   CACHE_STORE=file
   QUEUE_CONNECTION=sync
   ```
   *(Con esto, Laravel NUNCA intentará consultar ni crear las tablas `sessions`, `cache`, `jobs` ni `failed_jobs`).*

2. **Reutilizar la tabla existente `public.usuarios` en lugar de `users`:**
   En el modelo `app/Models/User.php` (o `app/Models/Usuario.php`):
   ```php
   namespace App\Models;
   use Illuminate\Foundation\Auth\User as Authenticatable;

   class Usuario extends Authenticatable
   {
       protected $table = 'usuarios';
       protected $primaryKey = 'id_usuario';
       public $timestamps = true;

       protected $fillable = [
           'id_rol', 'nombre_completo', 'correo', 'password_hash', 
           'activo', 'participa_round_robin'
       ];

       protected $hidden = [
           'password_hash'
       ];

       // Indicar a Laravel que la contraseña está en 'password_hash'
       public function getAuthPassword()
       {
           return $this->password_hash;
       }

       // Relación con Rol
       public function rol()
       {
           return $this->belongsTo(Rol::class, 'id_rol', 'id_rol');
       }

       public function esAdmin(): bool
       {
           return $this->id_rol == 1;
       }
   }
   ```

3. **Regla de Oro para el Documento PUDS / DER del 2P:**
   En los diagramas de clases, DER y MER del documento entregable, **SOLO deben figurar las 17 tablas del negocio**. Las tablas técnicas de Laravel (`migrations`, tokens, etc.) deben ser excluidas al 100% de la documentación académica.

---

## 🗄️ 2. Estructura Físico-Lógica de la Base de Datos (PostgreSQL Oficial)

La base de datos oficial (`db.tecnoweb.org.bo:5432/db_grupo05sc`) cuenta con **17 tablas relacionales**, agrupadas en 3 categorías:

```mermaid
erDiagram
    roles ||--o{ usuarios : "asigna rol"
    usuarios ||--o{ leads : "atiende (vendedor)"
    usuarios ||--o{ asignaciones_lead : "asigna / recibe"
    usuarios ||--o{ comprobantes_pago : "sube / revisa"
    usuarios ||--o{ bitacora : "registra accion"
    usuarios ||--o{ recordatorios : "posee tarea"
    
    origenes_lead ||--o{ leads : "canal captacion"
    profesiones ||--o{ leads : "area formativa"
    etapas_pipeline ||--o{ leads : "etapa embudo"
    motivos_perdida ||--o{ leads : "causa descarte"
    
    leads ||--|{ lead_interes : "COMPOSICION (ON DELETE CASCADE)"
    leads ||--|{ asignaciones_lead : "COMPOSICION (ON DELETE CASCADE)"
    leads ||--|{ comprobantes_pago : "COMPOSICION (ON DELETE CASCADE)"
    leads ||--|{ envios_matricula : "COMPOSICION (ON DELETE CASCADE)"
    leads ||--|{ bitacora : "COMPOSICION (ON DELETE CASCADE)"
    leads ||--|{ recordatorios : "COMPOSICION (ON DELETE CASCADE)"
```

### Categoría A: Tablas Catálogo / Lookups (Paramétricas)
1. **`roles`**:
   * `id_rol` (BIGINT PK), `nombre` (VARCHAR 30: `Administrador`, `Coordinador`, `Vendedor`), `descripcion`.
2. **`etapas_pipeline`**:
   * `id_etapa` (BIGINT PK), `nombre` (VARCHAR 30), `orden` (INT).
   * Valores oficiales (1 a 6):
     * `1: Nuevo` (Bolsa Común)
     * `2: En Contacto`
     * `3: En Seguimiento`
     * `4: Promesa de Pago`
     * `5: Matriculado` (Ganado / Cerrado con éxito)
     * `6: Perdido` (Descartado con justificación)
3. **`origenes_lead`**:
   * `id_origen` (BIGINT PK), `nombre` (VARCHAR 50: `Facebook`, `TikTok`, `Instagram`, `Web`, `Feria`, `WhatsApp`, `Referido`).
4. **`motivos_perdida`**:
   * `id_motivo` (BIGINT PK), `nombre` (VARCHAR 80: `Factor economico / Precio elevado`, `Falta de tiempo / Horarios incompatibles`, `Ya no interesado`, `Eligio otra institucion`, `No cumple requisitos academicos`, `Numero inexistente / No responde`).
5. **`profesiones`**:
   * `id_profesion` (BIGINT PK), `nombre` (VARCHAR 100).
   * *Ajuste 1P:* Nombres limpios, cortos y sin tildes para evitar desbordes en UI:
     * `1: Ingenieria de Sistemas`, `2: Ingenieria Informatica`, `3: Administracion de Empresas`, `4: Auditoria`, `5: Ingenieria Comercial`, `6: Derecho`, `7: Medicina`, `8: Educacion`, `9: Estudiante Universitario`, `10: Bachiller`.
6. **`descuentos`**:
   * `id_descuento` (BIGINT PK), `nombre`, `porcentaje` (NUMERIC 5,2), `descripcion`, `activo` (BOOLEAN).

---

### Categoría B: Entidades Principales
7. **`usuarios`**:
   * `id_usuario` (BIGINT PK), `id_rol` (FK `roles`), `nombre_completo`, `correo` (UNIQUE), `password_hash`, `activo` (BOOLEAN, default true), `participa_round_robin` (BOOLEAN, default false para admin/coord, true para vendedores).
   * *Cuentas Oficiales en Producción:*
     * ID 1: Nataly Martinez (`nataly.vane.mm@gmail.com`) - Admin
     * ID 2: Nicol Herbas (`nicol.gherbas@gmail.com`) - Admin
     * ID 3: Jael Sandoval (`sandovaljael08@gmail.com`) - Coordinadora
     * ID 4: Vanessa Martinez (`nvmartinezm126@ficct.uagrm.edu.bo`) - Vendedora FICCT
     * ID 5: Nataly Vanessa (`vanessamartinez1@upb.edu`) - Vendedora UPB
     * ID 6: Nataly Valenzuela (`33natymaxi@gmail.com`) - Admin

8. **`leads` (Prospectos)**:
   * `id_lead` (BIGINT PK).
   * Datos de contacto: `nombre` (VARCHAR 100), `telefono` (VARCHAR 20), `correo` (VARCHAR 100).
   * Relaciones catálogo: `id_origen` (FK `origenes_lead`), `id_profesion` (FK `profesiones`).
   * Estado y asignación: `id_etapa` (FK `etapas_pipeline`, default 1), `id_vendedor` (FK `usuarios`, nullable; `NULL` = Bolsa Común).
   * Cierre por pérdida: `id_motivo_perdida` (FK `motivos_perdida`, nullable), `comentario_perdida` (TEXT).
   * Formalización matrícula: `ci` (VARCHAR 20), `fecha_nacimiento` (DATE), `ciudad_expedido` (VARCHAR 50).
   * Auditoría: `created_by` (FK `usuarios`), `created_at`, `updated_at`.

---

### Categoría C: Entidades Fuertemente Dependientes (Composición `ON DELETE CASCADE`)
9. **`lead_interes`**:
   * `id_interes` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `tipo` (`PROGRAMA` o `MODULO`), `id_version_externo`, `id_modulo_externo`, `nombre_snapshot` (VARCHAR 150).
10. **`asignaciones_lead`**:
    * `id_asignacion` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `id_vendedor_anterior` (FK `usuarios` NULL), `id_vendedor_nuevo` (FK `usuarios` NOT NULL), `asignado_por` (FK `usuarios` NOT NULL), `tipo` (`MANUAL`, `ROUND_ROBIN`, `TRANSFERENCIA`), `motivo` (VARCHAR 200), `created_at`.
11. **`comprobantes_pago`**:
    * `id_comprobante` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `subido_por` (FK `usuarios`), `archivo_url` (VARCHAR 255), `tipo_archivo` (default `TRANSF`), `monto` (NUMERIC 10,2), `estado` (`PENDIENTE`, `APROBADO`, `RECHAZADO`), `revisado_por` (FK `usuarios`), `fecha_revision`, `comentario_rechazo` (TEXT), `created_at`, `updated_at`.
12. **`envios_matricula`**:
    * `id_envio` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `id_comprobante` (FK `comprobantes_pago`), `payload` (JSONB), `created_at`.
13. **`bitacora` (o `bitacora_leads`)**:
    * `id_bitacora` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `id_usuario` (FK `usuarios`), `tipo_accion` (VARCHAR 50), `descripcion` (TEXT), `detalle_anterior` (TEXT), `detalle_nuevo` (TEXT), `created_at`.
14. **`recordatorios`**:
    * `id_recordatorio` (BIGINT PK), `id_lead` (FK `leads` NOT NULL `ON DELETE CASCADE`), `id_vendedor` (FK `usuarios`), `titulo` (VARCHAR 150), `fecha_recordatorio` (TIMESTAMP), `completado` (BOOLEAN, default false), `created_at`, `updated_at`.

---

## 📐 3. "Ojito Corregir": Relaciones en Diagrama de Clases (UML)

En la defensa del 1P se identificaron errores comunes en la simbología de Enterprise Architect. Para el 2P deben estar perfectamente dibujados:

### Regla Fundamental de UML:
> **EL ROMBO SIEMPRE VA EN EL CONTENEDOR / PADRE / TODO.**  
> **NUNCA en el hijo.** Si pones el rombo en el hijo, estás diciendo que el hijo contiene al padre.

| Relación | Tipo en UML | Símbolo en EA | Lado del Rombo | Justificación en la BD |
| :--- | :---: | :---: | :---: | :--- |
| **`Lead` ➔ `LeadInteres`** | **Composición** | Rombo Negro `◆` | Pegado a **`Lead`** | Clave foránea `NOT NULL` con `ON DELETE CASCADE`. Si muere el lead, mueren sus intereses. |
| **`Lead` ➔ `ComprobantePago`** | **Composición** | Rombo Negro `◆` | Pegado a **`Lead`** | `ON DELETE CASCADE`. Un voucher de pago no tiene razón de existir huérfano sin su prospecto. |
| **`Lead` ➔ `AsignacionLead`** | **Composición** | Rombo Negro `◆` | Pegado a **`Lead`** | `ON DELETE CASCADE`. El historial de transferencias pertenece al lead. |
| **`Lead` ➔ `Bitacora`** | **Composición** | Rombo Negro `◆` | Pegado a **`Lead`** | `ON DELETE CASCADE`. Las notas de seguimiento mueren con el lead. |
| **`Lead` ➔ `Recordatorio`** | **Composición** | Rombo Negro `◆` | Pegado a **`Lead`** | `ON DELETE CASCADE`. Tareas comerciales atadas a ese prospecto. |
| **`Lead` ➔ `Profesion`** | **Asociación** | Línea simple `───` | Sin rombo | Catálogo independiente. Si eliminas un lead, la profesión "Sistemas" sigue existiendo. |
| **`Lead` ➔ `OrigenLead`** | **Asociación** | Línea simple `───` | Sin rombo | Catálogo independiente. |
| **`Lead` ➔ `Usuario (Vendedor)`** | **Asociación** | Línea simple `───` | Sin rombo | El vendedor es un empleado que existe con o sin leads asignados. |
| **`Usuario` ➔ `Rol`** | **Asociación** | Línea simple `───` | Sin rombo | Catálogo de roles independiente. |

```text
DISEÑO CORRECTO:
+------------+                            +-------------------+
|    Lead    | ◆1---------------------0..*|  ComprobantePago  |
+------------+  (Rombo NEGRO en Lead)     +-------------------+

DISEÑO INCORRECTO (AL REVÉS):
+------------+                            +-------------------+
|    Lead    | 1---------------------0..*◆|  ComprobantePago  |  <--- ERROR GRAVE (Rombo en el hijo)
+------------+                            +-------------------+
```

---

## ⚙️ 4. Reglas de Negocio Clave Pulidas en 1P (Aplicar en Frontend & Backend Web)

### A. Validación de Teléfonos Celulares y Fijos (Bolivia)
En el backend de Laravel (FormRequests) y en JavaScript (Vue/Blade):
* Limpieza: eliminar espacios, guiones, paréntesis y prefijo `591`.
* Longitud: 7 u 8 dígitos estrictamente numéricos.
* **Celulares (8 dígitos):** Deben iniciar obligatoriamente con **`6` o `7`** (ej. `70011223`, `68901234`).
* **Teléfonos Fijos (7 dígitos):** Deben iniciar con **`3`** (Santa Cruz), **`2`** (La Paz) o **`4`** (Cochabamba).

### B. Ciclo de Vida del Embudo y Reglas de Asignación
1. **Captación (`REGISTRARPROSPECTO` ➔ Formulario "Nuevo Lead"):**
   * El lead siempre nace con: `id_etapa = 1` ("Nuevo") e `id_vendedor = NULL`.
   * Pasa automáticamente a la **Bolsa Común**.
   * *Control de Permisos:* Durante el 1P establecimos que solo el **Admin** registra prospectos (o se abre comentando la línea de RBAC si el docente lo pide).
2. **Asignación Manual (`ASIGNARMANUAL` ➔ Botón "Tomar Lead" / "Asignar"):**
   * **REGLA DE ORO:** Solo se puede asignar manualmente si el lead **NO tiene vendedor** (`id_vendedor IS NULL`).
   * Si ya tiene vendedor, el sistema debe bloquearlo y exigir **Transferencia**.
3. **Transferencia Comercial (`TRANSFERIRLEAD` ➔ Modal "Reasignar Cartera"):**
   * Solo opera en leads que **YA tienen vendedor asignado**.
   * Requiere registrar el motivo de la reasignación en `asignaciones_lead`.
   * Permisos: Administrador o Coordinador.
4. **Distribución Automática (`Round-Robin`):**
   * Toma a todos los leads en Bolsa Común (`id_vendedor IS NULL` y `id_etapa = 1`).
   * Consulta a los usuarios donde `id_rol = 3` (Vendedor), `activo = true` y `participa_round_robin = true`.
   * Reparte equitativamente según el último vendedor asignado y avanza a Etapa 2 ("En Contacto").

### C. Transición en el Embudo Kanban (Drag & Drop en Web)
* **De Etapa 1 a 2:** Requiere que el lead tenga vendedor asignado.
* **A Etapa 5 (Matriculado):**
  * NO se puede arrastrar manualmente si no existe un **Comprobante de Pago Aprobado** (`comprobantes_pago.estado = 'APROBADO'`) y datos de alumno completos (`ci`, `fecha_nacimiento`, `ciudad_expedido`).
* **A Etapa 6 (Perdido):**
  * Al mover a la columna "Perdido", la interfaz DEBE abrir un modal obligatorio exigiendo:
    1. Selección de un motivo del catálogo (`motivos_perdida`).
    2. Comentario explicativo (mínimo 5 caracteres).

### D. Aprobación de Pagos y Conversión
* El comprobante se sube con archivo (URL o storage local) y queda en `PENDIENTE`.
* Solo **Administrador o Coordinador** puede hacer clic en "Aprobar Pago" o "Rechazar Pago".
* Si es rechazado, se exige un `comentario_rechazo`.
* Al aprobar, se vincula con el botón "Matricular Alumno" para pasar formalmente a Etapa 5 y registrar el payload en `envios_matricula`.

---

## 🗺️ 5. Mapeo: De Comandos de Correo (1P) a Interfaces Web (2P)

| Caso de Uso | Comando 1P (Email) | Interfaz Web 2P (Laravel / Vue / Blade) | Responsable Oficial |
| :--- | :--- | :--- | :---: |
| **CU1: Gestión de Usuarios** | `LISTARUSUARIOS[]`, `CREARUSUARIO[...]`, `TOGGLEUSUARIO[...]` | Módulo CRUD con tabla paginada, modales para nuevo usuario, switches para activar/desactivar y toggle de Round-Robin. | **Nataly** |
| **CU2: Captación y Oferta** | `REGISTRARPROSPECTO[...]`, `LISTAROFERTA[]`, `VINCULARINTERES[...]` | Formulario web con autocompletado de profesiones, selector de canales y buscador de programas/módulos para vincular. | **Jael** |
| **CU3: Asignación de Leads** | `BOLSACOMUN[]`, `ASIGNARMANUAL[...]`, `EJECUTARROUNDROBIN[]` | Vista "Bolsa Común" con selector de vendedores, botón para correr Round-Robin en lote y modal de Transferencia. | **Nicol** |
| **CU4: Embudo Kanban** | `VERKANBAN[]`, `MOVERETAPA[...]`, `MISLEADS[]` | Tablero Kanban interactivo con 6 columnas (Drag & Drop), badges de color por etapa y filtros por vendedor. | **Nicol** |
| **CU5: Motivos de Pérdida** | `MARCARPERDIDO[...]`, `LISTARPERDIDOS[]` | Modal automático al arrastrar a la columna "Perdido" y tabla de auditoría de prospectos dados de baja. | **Nicol** |
| **CU6: Pagos y Matrícula** | `REGISTRARCOMPROBANTE[...]`, `APROBARPAGO[...]`, `CONVERTIRAMATRICULA[...]` | Módulo de Tesorería: visualizador de comprobantes (PDF/imagen), botones de Aprobar/Rechazar y formulario de Matrícula (CI, fecha nac.). | **Nataly** |
| **CU7: Bitácora y Tareas** | `VERBITACORA[...]`, `AGREGARNOTA[...]`, `CREARRECORDATORIO[...]` | Timeline cronológico en la ficha del lead para notas históricas y widget de calendario/agenda de recordatorios comerciales. | **Nataly** |
| **CU8: Reportes y Métricas** | `REPORTEEMBUDO[]`, `REPORTECONVERSION[]`, `DASHBOARDVENDEDOR[]` | Dashboard analítico con gráficos interactivos (Chart.js / ApexCharts): embudo de conversión, origen de leads y rendimiento por vendedor. | **Jael** |

---

## 🔄 6. Flujo Comercial Completo: De Prospecto a Alumno Matriculado (User Journey en la Web)

El flujo comercial que defendimos con éxito en el 1P mediante comandos de correo debe replicarse paso a paso en la interfaz web de Laravel/Vue. Este es el **recorrido de negocio de punta a punta (End-to-End)**:

```mermaid
flowchart TD
    A["1. Login / Autenticación RBAC"] --> B["2. Consulta de Oferta y Catálogos"]
    B --> C["3. Formulario Captación (Lead nace en Etapa 1: Bolsa Común)"]
    C --> D["4. Ficha del Lead: Vincular Oferta Académica"]
    D --> E{"5. Asignación Comercial"}
    E -->|Manual desde Bolsa| E1["Asignar Vendedor (id_vendedor)"]
    E -->|Algoritmo Batch| E2["Round-Robin Automático"]
    E1 --> F["6. Lead pasa a Etapa 2 (En Contacto)"]
    E2 --> F
    F --> G["7. Seguimiento en Tablero Kanban (Etapa 3) + Notas en Bitácora + Recordatorios"]
    G --> H["8. Avance a Etapa 4 (Promesa de Pago)"]
    H --> I["9. Módulo Tesorería: Cargar Comprobante Bancario (Estado: PENDIENTE)"]
    I --> J{"10. Revisión Contable por Admin/Coord"}
    J -->|Aprobar| K["Comprobante APROBADO"]
    J -->|Rechazar| J1["Comprobante RECHAZADO (con motivo)"]
    K --> L["11. Formulario Matrícula: Registrar CI, Fecha Nac., Ciudad"]
    L --> M["12. Cierre Ganado: Mover a Etapa 5 (Matriculado) + Generar Constancia"]
    G -.->|Camino Alternativo de Descarte| N["Modal Marcar Perdido: Motivo catálogo + justificación"]
    N --> O["Cierre Perdido: Mover a Etapa 6 (Perdido)"]
    M --> P["13. Auditoría Gerencial: Dashboards y Métricas en Tiempo Real"]
    O --> P
```

### Paso a Paso Detallado para la Implementación Web:

1. **Paso 1: Autenticación y Control de Acceso (RBAC):**
   * Login por correo institucional y contraseña (valida contra `password_hash`).
   * *Menús dinámicos según rol:*
     * **Administrador (Rol 1):** Acceso total (CRUD de usuarios, reasignación, tesorería, reportes ejecutivos).
     * **Coordinador (Rol 2):** Vista global del embudo comercial, reasignación de cartera y aprobación de comprobantes.
     * **Vendedor (Rol 3):** Vista filtrada a "Mis Leads", su propio tablero Kanban, timeline de notas y agenda de recordatorios comerciales.
2. **Paso 2: Consulta de Oferta y Catálogos:**
   * Pantalla pública o interna con el catálogo de postgrados (Diplomados y Maestrías), mostrando arancel en Bs, duración y código oficial.
3. **Paso 3: Captación de un Nuevo Prospecto:**
   * Formulario modal en la web: Nombre completo, Teléfono boliviano (7/8 dígitos), Correo, Origen (select de `origenes_lead`) y Profesión (select de `profesiones`).
   * Al guardar, el backend asigna: `id_etapa = 1` ("Nuevo") e `id_vendedor = NULL`. El prospecto aparece en la **Bolsa Común**.
4. **Paso 4: Ficha del Lead y Vinculación de Interés Académico:**
   * Al abrir la ficha del lead, botón "Vincular Programa / Módulo".
   * Guarda en `lead_interes` el tipo de oferta, IDs y el nombre congelado (`nombre_snapshot`).
5. **Paso 5: Asignación Comercial (Bolsa Común vs Transferencia):**
   * *Caso A (Manual):* Dropdown en la Bolsa Común para asignar a un vendedor disponible. Pasa a Etapa 2 ("En Contacto").
   * *Caso B (Automático):* Botón "Ejecutar Round-Robin" que reparte equitativamente entre vendedores con `participa_round_robin = true`.
   * *Caso C (Reasignación):* Si el lead ya tiene vendedor, el botón manual se bloquea y se activa "Transferir Lead", exigiendo ingresar motivo de cambio y guardando la auditoría en `asignaciones_lead`.
6. **Paso 6: Seguimiento Comercial en Tablero Kanban:**
   * La tarjeta del lead se visualiza en la columna correspondiente.
   * Pestaña "Bitácora": Campo de texto para registrar cada contacto telefónico o mensaje de WhatsApp (inserta en `bitacora`).
   * Pestaña "Recordatorios": Selector de fecha y hora para agendar tareas pendientes (inserta en `recordatorios` con `completado = false`).
7. **Paso 7: Avance a Promesa de Pago (Etapa 4):**
   * Se arrastra la tarjeta a la columna "Promesa de Pago" cuando el prospecto confirma fecha estimada de depósito bancario.
8. **Paso 8: Carga y Aprobación de Comprobantes de Pago (Tesorería):**
   * Subida de archivo (PDF/imagen del voucher) indicando monto depositado y banco.
   * El comprobante nace con `estado = 'PENDIENTE'` en `comprobantes_pago`.
   * El Administrador o Coordinador visualiza el voucher y pulsa "Aprobar Pago" o "Rechazar Pago" (exigiendo motivo de rechazo si aplica).
9. **Paso 9: Formalización de Matrícula (Cierre Ganado - Etapa 5):**
   * Una vez aprobado el pago, se habilitan los campos académicos: Cédula de Identidad (`ci`), Fecha de Nacimiento (`fecha_nacimiento`) y Ciudad (`ciudad_expedido`).
   * Clic en "Confirmar Matrícula": El lead avanza a Etapa 5 ("Matriculado"), se almacena el payload en `envios_matricula` y la tarjeta se bloquea contra modificaciones comerciales.
10. **Paso 10: Descarte Comercial (Cierre Perdido - Etapa 6):**
    * Si el prospecto rechaza la oferta, se arrastra a la columna "Perdido".
    * La interfaz abre un **modal obligatorio** solicitando:
      - Motivo del catálogo (`motivos_perdida`).
      - Comentario explicativo (justificación comercial).
    * Se actualiza `leads.id_motivo_perdida`, `leads.comentario_perdida` y se audita en la bitácora.
11. **Paso 11: Auditoría Gerencial y Métricas (Dashboard):**
    * Gráficos interactivos de embudo de conversión, porcentaje de éxito por canal de origen y efectividad por vendedor.

---

## 🧪 7. Batería de Pruebas y Casos de Test (Equivalencias entre 1P y 2P)

En el 1P construimos una batería rigurosa de 18 pruebas automáticas (`TestRunner.java` y `TestProduccionLimpia.java`). En el 2P (Laravel) deben replicarse como **Feature Tests (PHPUnit / Pest)** o validarse en la interfaz:

| # | Prueba Validada en 1P | Equivalencia en Sistema Web (Laravel / Vue) | Criterio de Aceptación (Éxito) |
| :-: | :--- | :--- | :--- |
| **T1** | **Normalización de caracteres y espacios** (`CommandParser`) | Sanitización en FormRequests y middlewares con `trim()` y soporte UTF-8 (`ñ`, tildes). | Nombres con tildes o espacios dobles se guardan limpios sin corromper la BD. |
| **T2** | **Validación de Teléfonos Bolivianos** | Regla de validación personalizada (`App\Rules\TelefonoBolivianoRule`). | Acepta 8 dígitos (iniciados en 6 o 7) y 7 dígitos (fijos en 2, 3 o 4). Rechaza números que inicien en 8 o 1. |
| **T3** | **Integridad de Catálogos Cerrados** | Reglas `exists:origenes_lead,id_origen` y `exists:profesiones,id_profesion`. | Impide inyectar orígenes o profesiones inexistentes desde selects manipulados. |
| **T4** | **Control de Acceso RBAC por Rol** | Middleware de roles (`auth`, `role:admin`, `role:vendedor`) y Laravel Policies. | Vendedor recibe HTTP 403 Forbidden al intentar acceder a rutas de administración (`/usuarios`). |
| **T5** | **Aislamiento de Cartera Comercial** | Policy `LeadPolicy::update(User $user, Lead $lead)`: solo el vendedor dueño o admin puede editar. | Vendedor no puede ver ni modificar los prospectos de otro vendedor. |
| **T6** | **Bloqueo a Cuentas Inactivas** | Middleware de autenticación verifica `activo == true`. | Si `activo = false`, se rechaza el inicio de sesión con mensaje: *"Cuenta desactivada"*. |
| **T7** | **Anti-Colisión en Asignación Manual** | Validación en `AsignacionService`: `if ($lead->id_vendedor !== null) throw Error`. | Impide asignar manualmente un lead que ya tiene vendedor (exige transferir). |
| **T8** | **Transferencia Comercial Justificada** | FormRequest exige campo `motivo` (min: 5 caracteres) y verifica que el lead ya tuviera vendedor. | Se registra el traspaso en `asignaciones_lead` guardando vendedor anterior y nuevo. |
| **T9** | **Round-Robin con Filtro de Participación** | Consulta `where('id_rol', 3)->where('activo', true)->where('participa_round_robin', true)`. | Si un vendedor tiene el switch de Round-Robin apagado, no recibe ningún lead en el reparto. |
| **T10** | **Candado de Conversión a Matrícula** | Endpoint `POST /leads/{id}/matricular` valida que `comprobantes_pago` tenga `estado = 'APROBADO'`. | Falla con HTTP 422 si el voucher sigue en PENDIENTE o si faltan datos de CI/Fecha Nac. |
| **T11** | **Descarte con Motivo Obligatorio** | Modal de pérdida exige `id_motivo_perdida` y `comentario_perdida`. | No permite mover a Etapa 6 sin registrar la causa formal del rechazo. |
| **T12** | **Inmunidad a SQL Injection y Resiliencia** | Consultas con Eloquent ORM / PDO parametrizado y manejo de excepciones SQL. | Formularios inmunes a `' OR 1=1 --`. Si la BD se cae, se muestra vista `errors/500.blade.php` amigable sin trazas. |

---

## 📌 Checklist de Ajustes Rápidos para Iniciar el 2P

1. [ ] Conectar Laravel al PostgreSQL de cátedra (`DB_HOST=db.tecnoweb.org.bo`, `DB_PORT=5432`, `DB_DATABASE=db_grupo05sc`, `DB_USERNAME=grupo05sc`).
2. [ ] Configurar `.env` con `SESSION_DRIVER=file` y `CACHE_STORE=file` para evitar tablas basura.
3. [ ] Crear el modelo `Usuario` apuntando a la tabla existente `usuarios` con `password_hash`.
4. [ ] Verificar en el PUDS que todos los rombos de composición estén en **`leads`** y no en los hijos.
5. [ ] Replicar las validaciones estrictas de teléfono boliviano y reglas de asignación en los FormRequests.
6. [ ] Replicar el flujo comercial de 10 pasos en la navegación web y tablero Kanban.
7. [ ] Implementar los tests automáticos o pruebas de aceptación basadas en la tabla de equivalencias T1-T12.
