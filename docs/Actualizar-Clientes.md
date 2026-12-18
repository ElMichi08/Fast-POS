# Actualizar el POS con la tabla de clientes

Pasos para instalar la versión con clientes en el POS que ya está vendiendo, sin perder ventas, facturas ni clientes.

## Qué cambia

- La base pasa de la versión 10 a la 11 y nace la tabla `cliente`.
- **Al abrir la app por primera vez**, cada cédula o RUC que ya tiene factura pasa a la tabla, con los datos de su factura más reciente. Las facturas no cambian.
- Al cobrar no hay pasos nuevos. Con la cédula o el RUC, el nombre y el correo se llenan solos. La cédula también encuentra a quien está guardado con su RUC (cédula + `001`), y al revés.
- Cada factura guarda o corrige los datos de su cliente.
- En **Ajustes → Clientes** se importan, una sola vez, los clientes del sistema anterior.

## Antes de conectarse

1. Tener el archivo normalizado de clientes en el computador. **No se sube al repositorio**: tiene datos de personas.
2. Compilar el APK de la misma variante que está instalada (paso 2) desde la rama con estos cambios.

## En el POS

### 1. Ver qué está instalado

```
adb shell pm list packages | findstr fastpos
adb shell dumpsys package com.fastpos.app | findstr version
```

- `com.fastpos.app` es la versión final, firmada con la clave de entrega.
- `com.fastpos.app.rapida` es la de pruebas, firmada con la clave de depuración del computador que la compiló.

El APK nuevo debe ser **la misma variante y estar firmado con la misma clave**. Si no, Android no lo deja instalar encima.

### 2. Instalar encima, sin desinstalar

```
adb install -r ruta\al\app.apk
```

- `-r` reemplaza la app y **conserva los datos**.
- Si responde `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, la firma no coincide: **detenerse**. Desinstalar borraría todas las ventas y facturas del equipo.
- Si responde `INSTALL_FAILED_VERSION_DOWNGRADE`, el APK es más antiguo que el instalado: subir `versionApp` y compilar otra vez.

### 3. Abrir la app y revisar los clientes de las facturas

1. Abrir la app. La actualización de la base corre sola al iniciar.
2. **Ajustes → Clientes**: "Clientes guardados" debe ser igual al número de personas distintas que ya pidieron factura.
3. En una venta de prueba, elegir factura y escribir la cédula de alguien que facturó estos días: el nombre y el correo deben aparecer solos. Cancelar sin cobrar.

### 4. Importar los clientes del sistema anterior

1. Copiar el archivo normalizado al POS:
   ```
   adb push "Clientes normalizados.xlsx" /sdcard/Download/
   ```
2. **Ajustes → Clientes → Importar clientes de Excel** y elegir el archivo en Descargas.
3. Leer el aviso. Con el archivo normalizado del 18/12/2026, debería decir que se agregaron unos 9.679 clientes, menos los que ya estaban por sus facturas.
4. Importar dos veces no duplica: el segundo intento dice "No se agregaron clientes nuevos".

### 5. Comprobar y limpiar

1. Escribir la cédula de un cliente del sistema anterior: debe aparecer su nombre.
2. Borrar el archivo del POS cuando la importación esté confirmada:
   ```
   adb shell rm "/sdcard/Download/Clientes normalizados.xlsx"
   ```

## Reglas de la importación

- Solo se usan cédula o RUC, nombre y correo. Las demás columnas se ignoran.
- Se recupera el cero inicial que Excel quita a las cédulas de las provincias 01 a 09.
- Se descartan los números que no pasan la validación del SRI, el consumidor final y los pasaportes.
- **Lo que ya está en la app gana**: si alguien facturó estos días, sus datos no se reemplazan. Solo se completa el correo de quien no lo tenía.
- El archivo puede tener hasta 20.000 filas.
