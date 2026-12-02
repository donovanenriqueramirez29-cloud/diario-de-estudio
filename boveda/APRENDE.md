# Bóveda: cómo funciona por dentro

Esta guía explica la lógica de la app parte por parte, para que puedas entenderla, modificarla y explicarla tú mismo.

---

## 1. La idea en una frase

> Todo lo que guardas va a una base de datos **cifrada**. La llave de esa base de datos está **encerrada** con tu contraseña maestra (y opcionalmente con tu huella). Sin la contraseña o la huella, los datos no son más que bytes sin sentido.

---

## 2. Las tres capas de la app (patrón MVVM)

```
Pantalla (Compose)  →  ViewModel  →  Repositorio  →  Room / SQLCipher
     ui/screens          ui/            data/            data/
```

| Capa | Qué hace | Ejemplo |
|---|---|---|
| **Pantalla** | Dibuja y reacciona a toques. No guarda datos. | `HomeScreen.kt` |
| **ViewModel** | Guarda el estado de la pantalla y decide qué hacer. Sobrevive al girar el teléfono. | `VaultViewModel` |
| **Repositorio** | Único lugar que habla con la base de datos. | `VaultRepository.kt` |
| **Room + SQLCipher** | La base de datos real, cifrada. | `AppDatabase.kt` |

**¿Por qué separar así?** Si mañana cambias la base de datos, solo tocas el repositorio; las pantallas ni se enteran. Es el mismo principio de "cada clase con una responsabilidad" que verás en POO.

---

## 3. La seguridad, paso a paso

### 3.1 Dos claves: KEK y DEK

Este es el concepto más importante, así que vamos despacio.

- **DEK** (*Data Encryption Key*): una clave **aleatoria** de 256 bits que cifra la base de datos. Se crea una sola vez.
- **KEK** (*Key Encryption Key*): una clave que se **calcula** a partir de tu contraseña maestra. Su único trabajo es cifrar ("envolver") la DEK.

```
contraseña maestra + sal ──PBKDF2──► KEK ──cifra──► DEK ──cifra──► base de datos
```

**¿Por qué no usar la contraseña directamente para cifrar la base de datos?**
1. **Cambiar la contraseña sería lento y arriesgado:** habría que volver a cifrar toda la base de datos. Con KEK y DEK solo se vuelve a envolver la DEK, que son 32 bytes (ver `KeyVault.changePassword`).
2. **La huella puede envolver la misma DEK** con otra llave (la del Keystore). Dos "candados" distintos abren la misma caja.

### 3.2 PBKDF2: convertir una contraseña en una clave

Una contraseña como `MiPerro2026!` no sirve directamente como clave AES: AES necesita exactamente 32 bytes aleatorios. **PBKDF2** transforma la contraseña en 32 bytes, y lo hace **lento a propósito** (600,000 repeticiones de HMAC-SHA256).

- **¿Por qué lento?** Para ti, esperar ~1 segundo al desbloquear no importa. Para un atacante que prueba millones de contraseñas, cada intento cuesta ese mismo segundo. Eso convierte un ataque de horas en uno de siglos.
- **¿Qué es la sal?** 16 bytes aleatorios que se mezclan con la contraseña. Hacen que dos personas con la misma contraseña obtengan claves distintas, e impiden usar tablas precalculadas (*rainbow tables*). La sal **no es secreta**: se guarda junto a los datos.

Código: `CryptoCore.deriveKey`.

### 3.3 AES-256-GCM: cifrar y detectar alteraciones

GCM es un modo de AES que hace dos cosas a la vez:
1. **Cifra** (confidencialidad): nadie puede leer los datos.
2. **Autentica** (integridad): añade una "etiqueta" de 16 bytes. Si alguien cambia un solo bit, o si la clave es incorrecta, el descifrado **falla** en lugar de devolver basura.

Así es como la app sabe que escribiste mal la contraseña: la KEK sale distinta, GCM rechaza la etiqueta y `decrypt` devuelve `null`. **La contraseña nunca se compara con nada guardado, porque no está guardada en ninguna parte.**

Cada cifrado usa un **IV** (vector de inicialización) aleatorio de 12 bytes. Nunca se debe repetir un IV con la misma clave, por eso se genera uno nuevo cada vez.

Código: `CryptoCore.encrypt` y `CryptoCore.decrypt`. Las pruebas que lo verifican están en `app/src/test/.../CryptoTest.kt`.

### 3.4 SQLCipher: cifrar la base de datos completa

Room normalmente guarda todo en un archivo SQLite **legible**. SQLCipher es una versión de SQLite que cifra cada página del archivo con AES-256. Le pasamos la DEK al abrir la base de datos (`AppDatabase.open`).

Ciframos **todo**, no solo las contraseñas, porque los links de tu panel de negocio o de tus cuentas también revelan información.

### 3.5 La huella (Android Keystore)

El **Android Keystore** es una zona protegida del teléfono (muchas veces un chip aparte) donde se crean claves que **nunca salen de ahí**: ni siquiera la app puede leerlas. Solo puede pedirle al Keystore "cifra esto" o "descifra esto".

Creamos una clave con `setUserAuthenticationRequired(true)`: el Keystore **se niega a usarla** hasta que pongas la huella. Con esa clave envolvemos la DEK.

Además, `setInvalidatedByBiometricEnrollment(true)` hace que, si alguien registra una huella nueva en el teléfono, la clave se destruya. Así, alguien que conozca el PIN del teléfono no puede agregar su propia huella para entrar a Bóveda. En ese caso entras con la contraseña maestra y vuelves a activar la huella.

Código: `KeyVault.kt` (sección "Huella") y `BiometricHelper.kt`.

### 3.6 Otras protecciones

| Protección | Dónde está | Por qué |
|---|---|---|
| Sin permiso de INTERNET | `AndroidManifest.xml` | Aunque una librería tuviera un fallo, no podría enviar datos fuera. |
| `FLAG_SECURE` | `MainActivity.onCreate` | Impide capturas de pantalla y oculta la app en "recientes". |
| `allowBackup=false` | Manifiesto + `data_extraction_rules.xml` | Evita que Android copie los archivos a la nube sin tu control. |
| Portapapeles temporal | `ClipboardHelper.kt` | Otras apps pueden leer el portapapeles, así que se borra a los 30 s. |
| Bloqueo automático | `BovedaApp.kt` | Al salir de la app, la DEK se borra de la memoria (`fill(0)`). |
| Generador con `SecureRandom` | `PasswordGenerator.kt` | `java.util.Random` es predecible; `SecureRandom` no. |

---

## 4. El respaldo (`.boveda`)

Formato del archivo:

```
"BOVEDA1" | sal (16 bytes) | iteraciones (4 bytes) | IV + datos cifrados
```

1. Se convierten todos los elementos a JSON (`VaultRepository.exportJson`).
2. Se deriva una clave nueva con tu contraseña y una sal **nueva**.
3. Se cifra con AES-GCM.

Al importar se hace lo contrario. Si la contraseña es incorrecta, GCM lo detecta (ver 3.3).

---

## 5. Compartir links desde otras apps

En el manifiesto, `MainActivity` declara un `intent-filter` con `ACTION_SEND` y `text/plain`. Eso hace que Bóveda aparezca en el menú *Compartir* de Chrome, YouTube y otras apps. `MainActivity.handleShareIntent` recibe el texto, `VaultViewModel.onShared` extrae la URL con una expresión regular, y se abre la pantalla de edición con los datos ya llenados.

---

## 6. Versión 1.1: migraciones y preferencias

### 6.1 Migración de base de datos (1 → 2)

En la versión 1.1 las categorías tienen **color**, así que la tabla `categories` necesita una columna nueva. Pero tu teléfono ya tiene una base de datos con la estructura vieja. Hay dos opciones:

- ❌ Borrarla y crearla de nuevo, y perderías todo.
- ✅ **Migrarla**: decirle a Room exactamente cómo transformar la versión 1 en la 2.

```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
    }
}
```

Al abrir la base de datos, Room compara la versión guardada (1) con la del código (2) y ejecuta la migración. Después **verifica** que la tabla resultante sea idéntica a la que describe la entidad `Category`. Por eso la entidad lleva `@ColumnInfo(defaultValue = "0")`: debe coincidir con el `DEFAULT 0` del SQL. Los archivos `app/schemas/.../1.json` y `2.json` guardan cómo era cada versión.

**Regla:** cada vez que cambies una entidad, sube `version` en `@Database` y escribe su migración.

### 6.2 Preferencias que se actualizan solas

`AppSettings.kt` guarda el tema, el color de acento, el orden y la vista compacta en `SharedPreferences` (no van cifradas porque no son secretas). Cada una es un `StateFlow`: cuando cambias el color en Ajustes, `MainActivity` lo está "observando" y vuelve a dibujar todo con el nuevo tema al instante.

El tema completo se genera a partir de **un solo color** con `lerp` (mezcla de colores), en `ui/theme/Theme.kt`.

### 6.3 Pedir la huella en el momento correcto

`UnlockScreen` usa `repeatOnLifecycle(RESUMED)` para pedir la huella solo cuando la pantalla está realmente visible. Si se pidiera con la app en segundo plano, Android ignoraría el diálogo.

---

## 7. Versión 1.2: el apartado de Deudas

### 7.1 El dinero nunca va en `Double`
Prueba esto en Kotlin: `println(0.1 + 0.2)`. Imprime `0.30000000000000004`. Los `Double` guardan los números en binario, y muchos decimales (como 0.1) no tienen una representación exacta en binario, igual que 1/3 no la tiene en decimal (0.333…).

Por eso los montos se guardan en **centavos** como `Long`: C$ 1,250.50 se guarda como `125050`. Sumar enteros siempre es exacto. Mira `data/Money.kt` y sus pruebas en `MoneyTest.kt`.

### 7.2 Lo que se puede calcular, no se guarda
Una deuda guarda su **monto total**, y los abonos se guardan aparte (tabla `debt_payments`). Lo **pagado**, lo **pendiente** y si está **saldada** no se guardan: se calculan cada vez (`DebtWithPayments`):

```kotlin
val paidCents get() = payments.sumOf { it.amountCents }
val remainingCents get() = debt.amountCents - paidCents
val isSettled get() = paidCents >= debt.amountCents
```

Si guardáramos "pendiente" en la base de datos, cada abono tendría que actualizarlo, y un error podría dejarlo desincronizado. Calculándolo, eso es imposible. Esta idea se llama **evitar datos derivados** (normalización).

### 7.3 Relación uno a muchos
Una deuda tiene **muchos** abonos. La tabla de abonos tiene una columna `debtId` que apunta a su deuda (**clave foránea**). Con `onDelete = CASCADE`, al borrar una deuda SQLite borra sus abonos automáticamente. `@Relation` le dice a Room que junte cada deuda con su lista de abonos.

### 7.4 AutoMigration
Las tablas de deudas son **nuevas**, no cambian nada existente. Por eso Room puede generar la migración 2 → 3 solo, comparando `2.json` con `3.json`: `@AutoMigration(from = 2, to = 3)`. La 1 → 2 se escribió a mano porque además tenía que rellenar datos (los colores).

---

## 8. Versión 1.4: Ahorros

### 8.1 Depósitos y retiros con UN solo número
Cada movimiento guarda su monto con signo: depósito `+50000`, retiro `-20000`. Así el saldo es simplemente la suma de todos (`movements.sumOf { it.amountCents }`), sin `if`. Igual que en Deudas, el saldo y el progreso **se calculan**, no se guardan.

### 8.2 Las matemáticas del plan (`SavingsMath.kt`)
- **¿Cuánto por semana?** Faltan C$ 10,000 y quedan 70 días: 70 / 7 = 10 semanas, entonces 10,000 / 10 = C$ 1,000 por semana. Se redondea **hacia arriba** (`ceil`), porque si redondeas hacia abajo te quedas corto al final.
- **Ritmo:** lo que llevas ahorrado entre los días transcurridos desde tu primer depósito (mínimo 7 días, para que un depósito grande el primer día no infle el promedio).
- **Proyección:** lo que falta entre tu ritmo diario da los días que te faltan, y eso se suma a hoy.
- **Racha:** las semanas seguidas (de lunes a domingo) con al menos un depósito. Si esta semana todavía no depositas, la racha no se rompe hasta el domingo.

Todo eso son funciones puras con 10 pruebas en `SavingsMathTest.kt`. Léelas: cada prueba es un ejemplo resuelto.

### 8.3 WorkManager (el recordatorio)
Para avisar cada semana aunque la app esté cerrada **no** sirve un `Thread.sleep` ni un temporizador: Android detiene las apps en segundo plano. WorkManager le pide al sistema que ejecute un trabajo (`ReminderWorker`) cada 7 días, y sobrevive a reinicios del teléfono. Ver `SavingsReminder.kt`.

### 8.4 Mínimo privilegio
WorkManager declara permisos que Bóveda no usa (estado de red, servicio en primer plano). En el manifiesto se quitan con `tools:node="remove"`. **Regla de seguridad:** una app solo debe tener los permisos que de verdad necesita. Bóveda sigue sin permiso de INTERNET.

### 8.5 Separar el dibujo del estado (otra vez)
La celebración con confeti tiene dos partes: `CelebrationOverlay`, que anima `t` de 0 a 1, y `CelebrationContent`, que dibuja el confeti para un `t` dado. El confeti son 70 rectángulos con posición, velocidad, deriva y giro aleatorios; **un solo número** (`t`) los mueve a todos.

---

## 9. Versión 1.5: rediseño y contraseñas mejoradas

### 9.1 Sistema de diseño (`ui/theme/Theme.kt` y `ui/components/`)
- **Tokens:** los colores de claro y oscuro (`colorScheme`), los radios (`Radius.S/M/L`), las formas y la tipografía se definen **una sola vez**. Las pantallas piden `MaterialTheme.colorScheme.surface`, nunca un color fijo. Es el equivalente a las variables CSS.
- **Componentes reutilizables:** `AppCard`, `CircleIconButton`, `AccentPill`, `OutlinePill`, `SegmentedTabs`, `UnderlineTabs`, `TagChip`, `CollapsibleCard`, `StatBox`, `MiniStat`, `SettingsRow`, `FloatingNavBar`, `AppTopBar` y `ServiceIcon`. Si mañana quieres esquinas más redondas, cambias un número en un solo lugar.
- **Error que corregimos:** un `Text` sin color usa `LocalContentColor`, que por defecto es **negro**. Antes lo ponía `Scaffold`; al quitarlo, en modo oscuro el texto salía negro sobre negro. Por eso el tema ahora define ese color.

### 9.2 Elevar el estado (*state hoisting*)
`ItemDetailScreen` conecta con el ViewModel y `ItemDetailContent` solo **recibe datos y avisa con funciones** (`onSave`, `onDelete`). Una pantalla así se puede previsualizar y probar sin base de datos. Es la misma idea que `WelcomeContent` y `CelebrationContent`.

### 9.3 Íconos sin internet
`ServiceIcon` elige, en orden: tu imagen de la galería, un emoji, la réplica del catálogo (color de la marca + inicial) o un monograma. No se descargan logos: eso exigiría el permiso de INTERNET y le diría a terceros qué cuentas tienes. La imagen se recorta y se reduce a 160 px (`loadIconFromUri`) para que pese pocos KB dentro de la base de datos cifrada.

### 9.4 Historial y revisión de seguridad
- Al guardar una contraseña **distinta**, `VaultRepository.saveItem` guarda la anterior en `password_history` **dentro de la misma transacción** (`withTransaction`): o se guardan las dos cosas, o ninguna.
- `PasswordHealth` (código puro, con pruebas) detecta contraseñas **débiles**, **repetidas** (agrupando por contraseña con `groupBy`) y **antiguas** (más de 365 días).

### 9.5 AutoMigration con columnas nuevas
Room puede agregar columnas solo si cada una tiene un **valor por defecto** (`@ColumnInfo(defaultValue = "")`). Por eso la migración 4 → 5 es automática.

---

## 10. Ideas para practicar (de fácil a difícil)

1. **Fácil:** agrega una categoría por defecto nueva en `DEFAULT_CATEGORIES` (`Entities.kt`).
2. **Fácil:** cambia los colores del tema en `ui/theme/Theme.kt`.
3. **Medio:** ordena la lista alfabéticamente. Pista: la consulta SQL de `ItemDao.observeAll`.
4. **Medio:** agrega un campo "código 2FA de respaldo" al tipo Contraseña. Tendrás que: agregar la columna en `Item`, subir la `version` de la base de datos y escribir una **migración** de Room.
5. **Medio:** en Deudas, agrega una pestaña "Vencidas" que muestre solo las que pasaron su fecha límite. Pista: `DebtTab` y el filtro en `DebtsViewModel`.
6. **Medio:** en Ahorros, agrega un botón para "duplicar" una meta cumplida (por ejemplo, el fondo de emergencia del próximo año).
7. **Medio:** agrega tu servicio favorito al catálogo en `data/Services.kt` (nombre, color, símbolo y dominio).
8. **Difícil:** bloquear la app tras 5 intentos fallidos durante 1 minuto. ¿Dónde guardarías el contador para que no se reinicie al cerrar la app?

---

## 11. Cómo compilar

```bash
cd boveda
./gradlew testDebugUnitTest   # pruebas del cifrado
./gradlew assembleDebug       # APK de prueba
./gradlew assembleRelease     # APK final (necesita keystore.properties)
```

`keystore.properties` (no está en el repo, a propósito):
```
storeFile=/ruta/a/boveda-release.jks
storePassword=...
keyAlias=boveda
keyPassword=...
```
