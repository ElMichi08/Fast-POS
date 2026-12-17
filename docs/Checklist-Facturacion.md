# Checklist de facturación electrónica (MVP)

**Meta:** vender, generar la factura, que el SRI la autorice y entregarla al comprador.
El respaldo legal y técnico está en [Investigacion-Facturacion-SRI.md](Investigacion-Facturacion-SRI.md). Las dudas tributarias las confirma un contador.

---

## 1. Qué pedir al cliente

### Firma electrónica
- [ ] Archivo `.p12` vigente, a nombre del dueño del RUC, y su fecha de caducidad.
- [ ] Que tenga a mano la contraseña. **La escribe él en la tableta**; no se pide por chat ni correo.

### Datos del RUC
Lo más fácil es pedir el **certificado de RUC en PDF** y confirmar con él:
- [ ] RUC y razón social, tal como constan en el SRI.
- [ ] Nombre comercial.
- [ ] Dirección de la matriz y del local donde se usará la app.
- [ ] Código del establecimiento (por ejemplo, `001`), y que esté abierto.
- [ ] Régimen: general, RIMPE Emprendedor o RIMPE Negocio Popular.
- [ ] Si está obligado a llevar contabilidad.
- [ ] Si es contribuyente especial o agente de retención, con el número de resolución.

### Numeración
- [ ] Si ya factura electrónicamente, y con qué sistema.
- [ ] Qué puntos de emisión usa y el último número de factura de cada uno.
- [ ] Si seguirá usando el otro sistema. En ese caso, la app necesita **su propio punto de emisión** para no repetir números.

### Trámites que hace él en SRI en línea
No se le pide la clave del SRI: entra él y envía una captura.
- [ ] En *Facturación electrónica → Validación de emisor*, comprobar que está autorizado para emitir. El SRI autoriza de oficio a los obligados; si no aparece, debe solicitarlo.
- [ ] Obligaciones tributarias al día.
- [ ] Convenio de débito registrado.

### Menú e impuestos
- [ ] Qué productos llevan IVA 15 % y cuáles 0 %, confirmado con su contador.
- [ ] Confirmación de que los precios del menú ya incluyen IVA.
- [ ] Si cobra el 10 % de servicio.
- [ ] Si es artesano calificado: que la calificación esté vigente, y si también vale el 0 % para lo que solo revende, como gaseosas y cervezas.

### Operación
- [ ] Logo, teléfono y correo del negocio para la factura.
- [ ] Marca y modelo de la tableta y de la impresora, si tiene.
- [ ] Si hay internet estable en el local.
- [ ] Contacto de su contador.

### Para empezar a probar basta con
`.p12`, certificado de RUC, punto de emisión y autorización de emisor.

---

## 2. Pasos para desarrollarla

### Trámites del proveedor (en paralelo)
- [ ] Preguntar al SRI cómo se registra un proveedor nuevo y agregar al RUC propio la actividad `J62021002`, en un establecimiento exclusivo.
- [ ] Tener listo el RUC del proveedor: va en cada factura.
- [ ] Opcional: conseguir una firma propia. Con ella y el RUC propio habilitado se puede probar sin el certificado del cliente.

### Paso 1. Una factura de prueba autorizada
Es el mayor riesgo, así que va primero, con datos fijos y sin pantallas.
- [x] Clave de acceso de 49 dígitos.
- [x] XML de la factura, incluido el RUC del proveedor.
- [ ] Firma XAdES-BES en Kotlin, comprobada con los [casos de prueba de sri-ecuador-go](https://github.com/OsirisRoman/sri-ecuador-go/tree/HEAD/vectores).
- [ ] Envío y consulta al ambiente de pruebas (`celcer`).

**Listo cuando:** la tableta firma una factura y el SRI responde `AUTORIZADO`. *Necesita el `.p12`; lo anterior a ese envío, no.*

### Paso 2. IVA por línea
- [ ] Calcular base e IVA de cada línea y sumar. Hoy se redondea una vez por tarifa y puede variar centavos respecto a la factura.

**Listo cuando:** venta, recibo y factura muestran el mismo desglose.

### Paso 3. Datos del negocio en Ajustes
- [x] Datos del RUC, régimen, establecimiento, punto de emisión y último número usado.
- [ ] Carga del `.p12`: validar contraseña, RUC y caducidad, y guardarlo cifrado.
- [x] Ambiente de pruebas o producción, siempre visible.

**Listo cuando:** si falta un dato, se puede vender, pero no facturar, y la app dice qué falta.

### Paso 4. Generar la factura de una venta
- [ ] Datos del comprador: cédula, RUC, pasaporte o consumidor final.
- [ ] Consumidor final: máximo USD 50 y aviso de que no se puede anular.
- [x] Tabla de facturas, con su migración.
- [x] Número consecutivo asignado una sola vez, aunque se pulse dos veces.
- [x] Guardar el XML firmado **antes** de enviarlo.
- [ ] Comprobar el XML contra el XSD oficial en las pruebas automáticas. Android no incluye ese validador, así que en la tableta se revisan las reglas principales.

**Listo cuando:** cada venta tiene como máximo una factura y ningún número se repite.

### Paso 5. Envío y seguimiento
- [ ] Envío en segundo plano con reintentos al volver el internet.
- [ ] Sin respuesta: consultar primero y reenviar solo si el SRI no la tiene.
- [ ] Rechazada: corregir y reenviar con la misma clave y el mismo número.
- [ ] Errores explicados en palabras simples.
- [ ] Filtros en Ventas: pendientes, autorizadas y con problemas.

**Listo cuando:** una factura hecha sin internet termina autorizada sin duplicarse.

### Paso 6. Entregar la factura
- [x] Elegir al cobrar: solo correo, o correo y papel.
- [x] RIDE en papel para la impresora de tickets, con la clave de acceso en código de barras.
- [x] RIDE en PDF A4, con la distribución del anexo 2 de la ficha técnica v2.34 (página 60).
- [x] Envío automático del PDF y el XML al correo del comprador.
- [x] Historial de facturas con su estado, para imprimirlas o enviarlas otra vez.
- [ ] Configurar en Ajustes el correo del negocio (Gmail con contraseña de aplicación).
- [x] Factura en papel comprobada en el equipo.
- [x] Factura recibida por correo.
- [x] Correo del comprador obligatorio en toda factura, porque la ficha técnica (numeral 4.7) exige enviársela.

**Listo cuando:** el comprador recibe el PDF y el XML.

### Paso 7. Pasar a producción
- [ ] Probar en `celcer`: IVA 15 % y 0 %, varias líneas, consumidor final, cédula, RUC, sin internet y un rechazo.
- [ ] Copia de las facturas y sus XML fuera de la tableta. Deben conservarse siete años.
- [ ] Revisión de una factura de prueba por el contador.
- [x] Cambio entre pruebas y producción en Ajustes, protegido con contraseña.
- [ ] Confirmar el último número y cambiar a producción.
- [ ] Emitir la primera factura real con el dueño presente y verificarla en el portal del SRI.

---

## 3. Fuera de este MVP

| Tema | Mientras tanto |
|---|---|
| Notas de crédito | Anular en el portal del SRI, hasta el día 7 del mes siguiente. No aplica a consumidor final |
| Suscripciones, usuarios con PIN y cierre de caja | Siguen en [Pendientes.md](Pendientes.md) |

## 4. Preguntas para el contador

- [ ] Si se vende sin internet y la factura se envía horas después, ¿hay problema?
- [ ] ¿Cuándo debe facturarse una venta a un comprador que no pide factura?
- [ ] ¿Basta entregar el PDF por WhatsApp o correo, o hay que imprimirlo?
- [ ] Si el cliente es negocio popular, ¿qué tarifa de IVA va en su factura electrónica?
- [ ] ¿Se puede usar un punto de emisión nuevo sin otro trámite?
