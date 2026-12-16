# Facturación electrónica SRI: investigación para el sistema POS

**Fecha:** 14 de diciembre de 2026 · **Base:** Ficha Técnica offline v2.34 (27/07/2026) y resoluciones del SRI

> No reemplaza la revisión de un contador. Cada afirmación indica su respaldo:
> **[O]** texto oficial leído directamente · **[S]** fuente secundaria (prensa, estudio jurídico, blog) · **[P]** propuesta de diseño, no norma.

---

## 1. Lo que más afecta al proyecto

1. **Transmitir es inmediato.** La Resolución 14 eliminó la frase "o hasta dentro de un máximo de cuatro días hábiles" [O1]; el cambio rige desde el 1 de enero de 2026 [O2]. El comprobante se transmite en el momento de generarlo.
2. **La factura se entrega al vender.** El artículo 17 del Reglamento de Comprobantes de Venta fija la entrega en el momento del acto o contrato [S1]. El sistema puede permitir facturar después, pero el negocio asume el riesgo.
3. **Vender este software te convierte en proveedor registrado.** Ver sección 7.
4. **El IVA no depende de que sea un restaurante.** Ver sección 6.

### Sanciones [O3]

Por cada infracción, en remuneraciones básicas unificadas (RBU):

| Contribuyente | No entregar comprobante | No transmitirlo |
|---|---|---|
| Negocio popular RIMPE | 1 | 1 |
| Persona natural no obligada a llevar contabilidad | 4 | 5 |
| Sociedad, o persona natural obligada a llevar contabilidad | 7 | 10 |
| Contribuyente especial | 10 | 15 |

La no entrega también puede causar clausura de 7 días, o de 10 si hay reincidencia.

---

## 2. Qué necesita cada negocio antes de facturar [O4]

1. RUC activo y obligaciones tributarias al día.
2. Convenio de débito registrado.
3. Certificado de firma electrónica en archivo `.p12`, de una entidad autorizada.
4. Solicitud de emisión en **pruebas** y luego en **producción**, en SRI en línea. Se hace una vez por ambiente.
5. Código de establecimiento y punto de emisión (por ejemplo, `001-001`).

El ambiente de pruebas es obligatorio, no tiene validez tributaria y no admite pruebas de carga.

---

## 3. Flujo técnico

```text
Venta registrada
   └─ El cajero pulsa "Generar factura"
        1. Validar datos y asignar secuencial
        2. Calcular la clave de acceso (49 dígitos)
        3. Construir el XML y validarlo contra el XSD
        4. Firmar con XAdES-BES usando el .p12
        5. Guardar el XML firmado en la tableta
        6. Enviar a Recepción ──► RECIBIDA │ DEVUELTA
        7. Esperar y consultar Autorización ──► AUTORIZADO │ NO AUTORIZADO │ en proceso
        8. Guardar la respuesta, entregar el RIDE y enviar XML y RIDE por correo
```

Los pasos 1 a 5 funcionan sin internet. En el esquema offline **la clave de acceso es también el número de autorización** [O4], y la fecha de autorización no es obligatoria en el RIDE que imprime el emisor [O4].

### 3.1 Clave de acceso [O4]

| Posición | Campo | Longitud |
|---|---|---|
| 1-8 | Fecha de emisión `ddmmaaaa` | 8 |
| 9-10 | Tipo de comprobante (`01` factura, `04` nota de crédito) | 2 |
| 11-23 | RUC del emisor | 13 |
| 24 | Ambiente (`1` pruebas, `2` producción) | 1 |
| 25-30 | Serie: establecimiento + punto de emisión | 6 |
| 31-39 | Secuencial | 9 |
| 40-47 | Código numérico, a criterio del emisor | 8 |
| 48 | Tipo de emisión (siempre `1`) | 1 |
| 49 | Dígito verificador, módulo 11 | 1 |

**Módulo 11:** multiplicar de derecha a izquierda por 2, 3, 4, 5, 6, 7 y repetir; sumar; calcular `11 - (suma mod 11)`. Si da 11, usar `0`; si da 10, usar `1`.

Caso de prueba de la ficha: `41261533` → suma 104 → verificador **6**.

### 3.2 Firma [O4]

- XAdES-BES, esquema 1.3.2, tipo *enveloped*, UTF-8.
- Algoritmo RSA-SHA1, con clave recomendada de 2048 bits.
- Certificado incluido en `KeyInfo` y también firmado.

### 3.3 Servicios web [O4]

Son **SOAP**, no REST.

| Servicio | Operación | Respuesta |
|---|---|---|
| `RecepcionComprobantesOffline?wsdl` | `validarComprobante(xml)` | `RECIBIDA` / `DEVUELTA` |
| `AutorizacionComprobantesOffline?wsdl` | `autorizacionComprobante(claveAccesoComprobante)` | `AUTORIZADO` / no autorizado, con motivos |
| `ConsultaComprobante?wsdl` | `consultarEstadoAutorizacionComprobante(claveAcceso)` | `AUTORIZADO`, `NO AUTORIZADO`, `PENDIENTE DE ANULAR`, `ANULADO` |

- Pruebas: `https://celcer.sri.gob.ec/comprobantes-electronicos-ws/`
- Producción: `https://cel.sri.gob.ec/comprobantes-electronicos-ws/`

Condiciones:

- La consulta es **asíncrona**: tras `RECIBIDA` se espera un tiempo parametrizable.
- El SRI puede tardar hasta **24 horas** en responder.
- Tamaño máximo: **320 KB** por comprobante.
- No se deben fijar en el código los certificados SSL del SRI, porque pueden cambiar sin aviso.

### 3.4 Errores y cómo reaccionar

| Código | Significado [O4] | Reacción del sistema [P] |
|---|---|---|
| 35 | XML inválido | Corregir y reenviar con la **misma** clave y secuencial |
| 39, 40 | Firma o certificado con problemas | Pedir revisión del `.p12` |
| 43 | Clave ya registrada | No reemitir: consultar la autorización |
| 45 | Secuencial ya registrado | Detener la emisión y revisar la numeración |
| 52 | Diferencias en los cálculos | Revisar el redondeo |
| 65 | Fecha extemporánea | Avisar al dueño |
| 70 | Clave en procesamiento | **No reenviar**: solo consultar |
| 2, 10, 56, 57, 63 | RUC, establecimiento o autorización con impedimento | Avisar al dueño; no se resuelve en el sistema |

La ficha exige reutilizar clave y secuencial al corregir un rechazo, emitir en orden cronológico y secuencial, y evitar reenvíos innecesarios.

---

## 4. Contenido del XML de factura

| Bloque | Contenido principal |
|---|---|
| `infoTributaria` | Ambiente, razón social, RUC, clave, establecimiento, punto de emisión, secuencial, dirección, leyenda RIMPE |
| `infoFactura` | Fecha, comprador, subtotales, impuestos, propina, total, formas de pago |
| `detalles` | Código, descripción, cantidad, precio, descuento e impuestos de cada producto |
| `infoAdicional` | Hasta 15 campos, incluido el **RUC del proveedor** |

**Códigos necesarios [O4]**

- **Identificación:** RUC `04`, cédula `05`, pasaporte `06`, consumidor final `07`, exterior `08`.
- **IVA** (impuesto `2`): 0 % → `0`, 15 % → `4`, 5 % → `5`, no objeto → `6`, exento → `7`, diferenciado → `8`.
- **Pago:** sin sistema financiero (efectivo) `01`, débito `16`, crédito `19`, otros del sistema financiero `20`.

**Decimales [O4]:** máximo dos en los valores; hasta seis en cantidad y precio unitario, desde la versión 1.1.0 del comprobante.

**Precio con IVA incluido [P]:** si un plato cuesta USD 5,00 al 15 %, la base es 4,35 y el IVA 0,65. El redondeo debe definirse una sola vez y probarse contra el SRI, porque una diferencia causa el error 52.

---

## 5. Consumidor final, anulación y contingencia

**Consumidor final**
- Identificación: trece nueves (`9999999999999`) [O4].
- Sobre **USD 50** hay que identificar al comprador [O4].
- **No se puede anular ni corregir con nota de crédito** una vez transmitida [O1]. Conviene pedir confirmación antes de emitirla.

**Comprador identificado**
- Anulación en línea hasta el **día 7** del mes siguiente [O2].
- Después, solo con nota de crédito, en los casos del Reglamento [O1, O2].

**Sin internet**
- Si por fuerza mayor o caso fortuito no se puede *generar* el comprobante electrónico, se admiten preimpresos, hasta el **1 %** del total emitido el año anterior [O3].
- No hay un modo de contingencia: se eliminó, y hoy solo existe la emisión normal [O4].
- **Sin respuesta en las normas leídas:** qué ocurre si la factura se genera y firma sin internet y se transmite horas después. Hay que consultarlo con el SRI.

**Conservación:** siete años. La Resolución 17 cita esta obligación para los comprobantes anulados [O2] y EDICOM la indica para todos los comprobantes electrónicos [S2].

---

## 6. IVA: la corrección importante

La comida preparada **sí lleva IVA del 15 %** [S3, S4]. Es probable que la idea contraria venga de los **negocios populares RIMPE**, cuya nota de venta no desglosa IVA [S5]. La diferencia está en el régimen del dueño, no en el tipo de negocio.

| Se configura en | Qué define |
|---|---|
| **Negocio** | Régimen: general, RIMPE Emprendedor o RIMPE Negocio Popular |
| **Producto** (con valor por defecto en su categoría) | Tarifa de IVA |
| **Tabla de tarifas** | Porcentaje y código SRI, editables si cambia la ley |

- Los contribuyentes RIMPE deben llevar una leyenda exacta en la etiqueta `contribuyenteRimpe` [O4]:
  - `CONTRIBUYENTE RÉGIMEN RIMPE`
  - `CONTRIBUYENTE NEGOCIO POPULAR - RÉGIMEN RIMPE`
- El negocio popular puede emitir nota de venta o factura electrónica, según la página del SRI [S6].
- El servicio del 10 % tiene una etiqueta propia, `propina`. El facturador del SRI valida que no supere el 10 % del subtotal [O4].

---

## 7. Tus obligaciones como proveedor

La Resolución NAC-DGERCGC26-00000027 creó un registro de proveedores de facturación electrónica.

- **Obligados:** quienes desarrollan y comercializan estos sistemas [S7].
- **Qué hacer:** agregar al RUC un establecimiento exclusivo con la actividad **J62021002** (desarrollo) [S7].
- **Plazo:** 30 días desde la publicación del 28 de julio de 2026. **Ya venció**, así que pregunta al SRI cómo se registra un proveedor nuevo.
- **En cada factura**, dentro de `infoAdicional` [O4]:

```xml
<campoAdicional nombre="RUC Proveedor">1790000000001</campoAdicional>
```

Quien usa el sistema solo para su propio negocio y no lo vende no está obligado a registrarse [S7].

---

## 8. Riesgos técnicos que hay que probar primero

1. **Firmar en Android.** Es el punto más incierto. Las librerías que cita el SRI son de Java, y las alternativas en JavaScript encontradas son muy nuevas. Hay que firmar una factura en la tableta real y lograr que `celcer` la autorice.
2. **Imprimir en el equipo real.** Las impresoras integradas suelen usar el SDK del fabricante; las Bluetooth suelen aceptar ESC/POS.
3. **Redondeo.** Comparar precios con y sin IVA incluido contra el ambiente de pruebas.

**Orden recomendado:** hacer estas tres pruebas antes de construir pantallas.

---

## 9. Qué confirmar con el SRI o un contador

1. ¿Qué pasa si una factura firmada sin internet se transmite horas después?
2. Si se factura una venta de un día anterior, ¿qué fecha de emisión corresponde?
3. ¿Cómo se registra un proveedor nuevo, vencido el plazo inicial?
4. ¿Qué tarifa usa un negocio popular cuando emite factura electrónica en vez de nota de venta?
5. ¿Cómo se declara el 10 % de servicio?
6. ¿Hubo reformas posteriores a las normas citadas aquí?

---

## Fuentes

**Oficiales, leídas directamente**
- **[O1]** [Resolución NAC-DGERCGC25-00000014](https://guru-soft.com/wp-content/uploads/2025/07/NAC-DGERCGC25-00000014-2.pdf) (copia alojada por un tercero)
- **[O2]** [Resolución NAC-DGERCGC25-00000017](https://www.fielweb.com/App_Themes/InformacionInteres/NAC-DGERCGC25-00000017.pdf) (copia alojada por un tercero)
- **[O3]** [Resolución NAC-DGERCGC24-00000022](https://www.sri.gob.ec/o/sri-portlet-biblioteca-alfresco-internet/descargar?id=02272baf-02db-4b03-bf07-67b85a46629b&nombre=NAC-DGERCGC24-00000022.pdf)
- **[O4]** [Ficha Técnica offline v2.34](https://www.sri.gob.ec/o/sri-portlet-biblioteca-alfresco-internet/descargar/f8d9bb36-5632-4f96-b463-b9265b55338c/FICHA%20TE%CC%81CNICA%20COMPROBANTES%20ELECTRO%CC%81NICOS%20ESQUEMA%20OFFLINE%20Versio%CC%81n%202.34.pdf)

**Secundarias, o consultadas solo por resumen de búsqueda**
- **[S1]** [Reglamento de Comprobantes de Venta](https://www.sri.gob.ec/o/sri-portlet-biblioteca-alfresco-internet/descargar/f3650927-c9e2-4985-a138-2b9ca3194c06/REGLAMENTO+DE+COMPROBANTES+DE+VENTA+RETENCI%D3N+Y+DOCUMENTOS+COMPLEMENTARIOS.pdf) (documento oficial, pero visto solo en resumen)
- **[S2]** [EDICOM: factura electrónica en Ecuador](https://edicomgroup.com/es/blog/como-es-la-factura-electronica-en-ecuador)
- **[S3]** [Naranjilla: facturar en un restaurante](https://naranjilla.app/blog/como-facturar-restaurante-negocio-comida-ecuador)
- **[S4]** [Facturia: tarifas de IVA](https://facturia.ec/guias/tarifas-iva-ecuador/)
- **[S5]** [Zypher: nota de venta RIMPE](https://www.zypher.ec/guias/nota-de-venta-rimpe)
- **[S6]** [SRI: RIMPE](https://www.sri.gob.ec/en/rimpe) (página oficial, vista solo en resumen)
- **[S7]** [Moore Ecuador: boletín 168](https://ec.moore-global.com/wp-content/uploads/sites/12/2026/09/Conectados-Moore-No.-168-SRI-crea-el-Registro-de-Proveedores-de-Sistemas-Informaticos-y-Servicios-de-Facturacion-Electronica.pdf)
