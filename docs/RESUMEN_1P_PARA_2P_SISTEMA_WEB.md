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

## 📌 Checklist de Ajustes Rápidos para Iniciar el 2P

1. [ ] Conectar Laravel al PostgreSQL de cátedra (`DB_HOST=db.tecnoweb.org.bo`, `DB_PORT=5432`, `DB_DATABASE=db_grupo05sc`, `DB_USERNAME=grupo05sc`).
2. [ ] Configurar `.env` con `SESSION_DRIVER=file` y `CACHE_STORE=file` para evitar tablas basura.
3. [ ] Crear el modelo `Usuario` apuntando a la tabla existente `usuarios` con `password_hash`.
4. [ ] Verificar en el PUDS que todos los rombos de composición estén en **`leads`** y no en los hijos.
5. [ ] Replicar las validaciones estrictas de teléfono boliviano y reglas de asignación en los FormRequests.
