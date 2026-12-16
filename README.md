# Fast Post

Punto de venta para tabletas y equipos de mano con Android. Funciona sin internet y guarda los datos del negocio solo en el equipo.

**Hoy incluye:** venta con notas para cocina, cobro en efectivo y transferencia, menú con categorías, importación desde Excel, historial de ventas y IVA configurable.
**En camino:** impresión, facturación electrónica (SRI, Ecuador), respaldos y suscripciones. Ver [Pendientes](docs/Pendientes.md).

Kotlin · Jetpack Compose · Room · Android 8 o superior

## Empezar

Abre la carpeta en Android Studio y ejecuta la variante **rapida**: es igual de veloz que la final e incluye un menú de ejemplo.

```
./gradlew assembleRapida        # APK para probar
./gradlew testRapidaUnitTest    # pruebas
```

## Ramas

| Rama | Para qué | Sale de | Se une a |
|---|---|---|---|
| `main` | Lo que está en producción | | |
| `develop` | Lo próximo que saldrá | `main` | |
| `feature/nombre` | Una función nueva | `develop` | `develop` |
| `fix/nombre` | Un arreglo que puede esperar | `develop` | `develop` |
| `release/0.2.0` | Preparar una versión | `develop` | `main` y `develop` |
| `hotfix/0.1.1` | Un arreglo urgente en producción | `main` | `main` y `develop` |

Todo entra por *pull request*. GitHub corre las pruebas y deja un APK para probar en la pestaña **Actions**.
Los mensajes de commit empiezan por el tipo: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build` o `ci`.

## Salir a producción

1. Crea `release/0.2.0` desde `develop` y cambia `versionApp` en `app/build.gradle.kts`.
2. Abre el pull request hacia `main`, prueba el APK en la tableta y únelo.
3. Etiqueta ese commit de `main`:
   ```
   git switch main && git pull
   git tag v0.2.0
   git push origin v0.2.0
   ```
4. GitHub compila, firma y publica el APK en **Releases**.
5. Une `main` a `develop` para que las dos queden iguales.

El cliente instala el APK nuevo encima del anterior y conserva sus datos, siempre que esté firmado con la misma clave.

### Clave de firma (una sola vez)

Con esta clave se firman todas las versiones. **Si se pierde, no se pueden actualizar los equipos ya instalados**: guárdala en dos lugares, fuera del repositorio.

```
keytool -genkeypair -v -storetype PKCS12 -keystore fast-post.jks -alias fastpost -keyalg RSA -keysize 4096 -validity 10000
```

En GitHub, entra a **Settings → Secrets and variables → Actions** y crea:

| Secreto | Valor |
|---|---|
| `FIRMA_BASE64` | El archivo `.jks` en base64 |
| `FIRMA_CLAVE` | La contraseña que elegiste |
| `FIRMA_ALIAS` | `fastpost` |

## Documentos

- [Requisitos](docs/Requisitos.MD): qué debe hacer la app.
- [Pendientes](docs/Pendientes.md): qué falta y en qué orden.
- [Investigación SRI](docs/Investigacion-Facturacion-SRI.md): base para la facturación.

Los dibujos vienen de [Fluent Emoji](https://github.com/microsoft/fluentui-emoji) (licencia MIT, incluida en la app).
