# Pagos

App Android para controlar gastos y ahorro personal.

Captura automáticamente los pagos con tarjeta (física, con el celular o en línea) leyendo las
notificaciones de compra del banco o de Google Wallet, y permite categorizarlos con un toque,
registrar gastos manuales, crear metas de ahorro y ver gráficas.

## Funciones

- **Captura automática** de compras desde las notificaciones de las apps de banco o billetera que elijas.
- **Categorización rápida** desde una notificación propia con las 3 categorías más probables.
- **Registro manual** de gastos en efectivo o sin notificación (también desde un widget).
- **Metas de ahorro** con el aporte calculado por día, semana o mes.
- **Presupuestos por categoría** con alertas al 80 % y al 100 %.
- **Gráficas** por día, semana y mes, y comparación con el periodo anterior.
- **Bloqueo** con PIN o huella.

Solo se registran **gastos**. Se descartan los ingresos, los pagos a la tarjeta de crédito
(para no contar dos veces), las transferencias entre cuentas propias, los reversos y los recordatorios.
Si Wallet y el banco notifican la misma compra, se guarda una sola vez.

## Privacidad

- Todo se procesa **en el celular**, sin internet. Nada se envía a servidores.
- La base de datos está **cifrada**.
- Nunca se guarda el texto completo de las notificaciones ni números de tarjeta.

## Instalación (APK)

1. Descarga el APK e instálalo. Android pedirá permitir la instalación de apps desconocidas.
2. **Android 13 o superior:** antes de dar el acceso a notificaciones, ve a
   *Ajustes → Apps → Pagos → menú ⋮ → Permitir configuración restringida*.
3. Abre la app y sigue el onboarding: acepta el acceso a notificaciones y elige las apps de tu banco o billetera.
4. **Xiaomi, Redmi y POCO:** en *Ajustes → Apps → Administrar apps → Pagos*, activa **Inicio automático**
   y en *Ahorro de batería* elige **Sin restricciones**. Sin esto, el sistema bloquea la captura automática.

Si tu banco no envía notificaciones push (o las tienes apagadas), la captura automática no funciona.
En ese caso puedes registrar los gastos a mano.

## Desarrollo

### Requisitos

- Android Studio (última versión estable)
- Un celular o emulador con Android 8.0 o superior

### Comandos

| Comando | Para qué |
| --- | --- |
| `./gradlew assembleDebug` | Compilar |
| `./gradlew installDebug` | Instalar en el celular conectado |
| `./gradlew testDebugUnitTest` | Correr los tests |
| `./gradlew ktlintCheck detekt` | Revisar estilo y calidad del código |

En PowerShell se escribe `.\gradlew` en lugar de `./gradlew`.

### Probar la captura sin comprar nada

Con el celular conectado por USB y la versión debug instalada, activa **ADB shell (debug)** en
*Ajustes → Apps escuchadas* y publica una notificación falsa.

PowerShell:

```powershell
adb shell 'cmd notification post -S bigtext -t ''Banco Ejemplo'' t1 ''Compra aprobada por $25.000 en EXITO con tu tarjeta ****0000'''
```

Git Bash:

```bash
adb shell "cmd notification post -S bigtext -t 'Banco Ejemplo' t1 'Compra aprobada por \$25.000 en EXITO con tu tarjeta ****0000'"
```

Para ver qué hace la app con cada notificación, filtra Logcat por `tag:PagosCapture`
o usa `adb logcat -s PagosCapture`. Estos mensajes solo existen en la versión debug y nunca incluyen
montos ni el texto de la notificación.
