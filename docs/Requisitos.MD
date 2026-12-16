# Fast Post: sistema POS para tableta Android — Especificación de Comportamiento

> **Cómo usar este documento (para humanos y asistentes):**
> Este archivo especifica el *comportamiento observable* del sistema en Gherkin, precedido por los invariantes que NO se rediscuten y seguido por apéndices de decisiones y pendientes.
> - El **Preámbulo** define restricciones de diseño inviolables. Cualquier propuesta que las contradiga es inválida por defecto.
> - Las **Features** describen qué hace el sistema en el MVP. Son la base para tests de aceptación reales.
> - Los **Apéndices** listan alcance futuro, stack y contexto legal: son contexto, NO comportamiento verificable del software.
> - Los Scenarios marcados con `# PROPUESTO` no fueron pedidos de forma explícita: cubren un hueco detectado y esperan confirmación.
> - El software ayuda a cumplir las normas del SRI, pero no garantiza el cumplimiento tributario del negocio. El respaldo está en [Investigacion-Facturacion-SRI.md](Investigacion-Facturacion-SRI.md).
>
> **Versión:** 0.11 · **Estado:** borrador · **Siguiente artefacto:** aplicación en Android Studio y pruebas técnicas de firma e impresión en la tableta real

---

## Preámbulo — Invariantes del sistema (no se rediscuten)

1. **Los datos del negocio se quedan en el negocio.** Productos, ventas, clientes y facturas se guardan en la tableta. Solo salen hacia el SRI, hacia el comprador que recibe su factura y hacia el respaldo que el dueño decida hacer.
2. **La nube solo administra licencias.** El servidor externo conoce el negocio, sus dispositivos y si está activo. Nunca recibe productos, ventas, clientes ni certificados.
3. **La facturación nunca bloquea la venta.** Se puede vender e imprimir comandas aunque falle el SRI, el internet o el certificado.
4. **Una persona decide facturar.** El cajero o el dueño genera cada factura; el sistema no la emite por su cuenta.
5. **El POS es genérico.** Nada en el núcleo supone que el negocio es un restaurante. No hay recetas ni merma.
6. **Las ventas registradas no cambian.** Modificar un producto o su precio solo afecta a ventas nuevas.
7. **Los impuestos son configurables.** Ninguna tarifa de IVA queda fija en el código.
8. **El cliente paga al ordenar.** Confirmar la orden registra el cobro en el mismo paso. El MVP no maneja cuentas abiertas.

> **Nota legal embebida (no es comportamiento):** el invariante 4 permite facturar después de la venta, pero la norma pide entregar el comprobante al vender y transmitirlo al generarlo. El riesgo de postergarlo es del negocio.

---

## Terminología

- **Dueño:** usuario con acceso a configuración, menú, ventas y facturación.
- **Cajero:** usuario que registra ventas y genera facturas.
- **Proveedor:** quien desarrolla el sistema y administra las licencias.
- **Venta:** orden confirmada con productos, cantidades, precios y forma de pago. No tiene estados de preparación.
- **Modo de IVA:** con IVA (todos los productos), sin IVA (ninguno) o por producto. Mientras el dueño no lo cambie, es sin IVA.
- **Categoría:** grupo de productos con nombre y dibujo. No se desactiva ni se elimina: solo se desactivan productos.
- **Forma de pago:** efectivo o transferencia.
- **Planilla de productos:** archivo de Excel del sistema anterior. Se lee una vez para la carga inicial; después, el menú vive solo en la tableta.
- **Comanda:** impresión para preparar la orden. No tiene valor tributario.
- **Factura:** comprobante electrónico generado a partir de una Venta.
- **RIDE:** representación impresa de la Factura.
- **Clave de acceso:** número de 49 dígitos que identifica la Factura ante el SRI.
- **Punto de emisión:** código de la caja ante el SRI, con numeración propia.
- **Consumidor final:** comprador sin identificar.
- **Período de gracia:** tiempo que el sistema funciona sin poder verificar la licencia. Es configurable.

**Estado de facturación de una Venta**

| Estado | Significado |
|---|---|
| `"SIN_FACTURA"` | No se ha generado la Factura |
| `"PENDIENTE_ENVIO"` | Firmada y guardada, aún no recibida por el SRI |
| `"EN_PROCESAMIENTO"` | Recibida por el SRI, sin respuesta final |
| `"AUTORIZADA"` | Aceptada por el SRI |
| `"DEVUELTA"` | Rechazada en la recepción; requiere corrección |
| `"NO_AUTORIZADA"` | Rechazada en la autorización; requiere corrección |

**Estado de licencia:** `"ACTIVA"` o `"SUSPENDIDA"`.

---

## Feature: Gestión del menú

  Como dueño
  Quiero crear, modificar y desactivar productos
  Para mantener al día lo que vendo

  Scenario: Producto nuevo con datos completos queda disponible para la venta
    Given que existe la categoría "Bebidas"
    When el dueño crea un producto con nombre, precio, categoría y dibujo
    Then el producto aparece en la pantalla de venta

  Scenario: Producto se marca con IVA cuando el modo es por producto
    Given que el Modo de IVA es por producto
    When el dueño activa "Agregar IVA" en un producto
    Then las ventas nuevas de ese producto llevan la tarifa general
    And los productos sin marcar se venden sin IVA

  Scenario: Producto con precio vacío o negativo no se guarda
    When el dueño intenta guardar un producto con precio vacío o negativo
    Then el sistema rechaza el cambio e indica el campo con error

  Scenario: Cambio de precio solo afecta a ventas nuevas
    Given una Venta registrada con un producto a USD 3.00
    When el dueño cambia el precio a USD 3.50
    Then la Venta registrada conserva el precio de USD 3.00
    And las ventas nuevas usan USD 3.50

  Scenario: Cambio de precio o de IVA actualiza la orden en curso
    Given una orden sin cobrar con un producto a USD 3.00
    When el dueño cambia el precio a USD 3.50
    Then la orden muestra y cobra USD 3.50

  Scenario: Producto desactivado se conserva en la orden que ya lo tenía
    Given una orden sin cobrar con un producto
    When el dueño desactiva ese producto
    Then el producto sigue en la orden con su último precio
    And ya no se puede elegir en la pantalla de venta

  Scenario: Producto desactivado deja de venderse y conserva su historial
    Given un producto que ya tiene ventas
    When el dueño lo desactiva
    Then el producto no aparece en la pantalla de venta
    And sus ventas anteriores se siguen consultando con su nombre y precio

  Scenario: Producto reactivado vuelve a la pantalla de venta
    Given un producto desactivado
    When el dueño lo reactiva
    Then el producto aparece en la pantalla de venta

  Scenario: Desactivación equivocada se puede deshacer
    Given que el dueño acaba de desactivar un producto
    When elige "Deshacer" en el aviso
    Then el producto vuelve a la pantalla de venta

  Scenario: Varias desactivaciones seguidas comparten un solo aviso
    Given que el dueño desactivó tres productos seguidos
    When elige "Deshacer" en el aviso
    Then los tres productos vuelven a la pantalla de venta

  Scenario: Código de producto repetido no se guarda
    Given un producto con el código "P0001"
    When el dueño crea otro producto con el código "P0001"
    Then el sistema indica que el código ya está en uso
    And no guarda el producto

  Scenario: Categoría nueva aparece al vender cuando tiene productos a la venta
    Given que el dueño creó la categoría "Postres"
    When le asigna un producto a la venta
    Then "Postres" aparece entre los filtros de la pantalla de venta

  Scenario: Categoría editada conserva sus productos
    Given la categoría "Llevar" con cuatro productos
    When el dueño cambia su nombre a "Para llevar"
    Then los cuatro productos pertenecen a "Para llevar"

  Scenario: Nombre de categoría repetido no se guarda
    Given la categoría "Bolones"
    When el dueño crea otra categoría con el nombre "bolones"
    Then el sistema indica que ya existe una categoría con ese nombre

  Scenario: Búsqueda de dibujo muestra solo los que coinciden
    When el dueño busca "camarón" o elige el grupo "Mariscos"
    Then el sistema muestra solo los dibujos que corresponden

  Scenario: Planilla de productos carga el menú inicial
    Given una Planilla de productos con códigos, nombres, categorías y precios
    When el dueño la importa
    Then los productos y sus categorías quedan guardados en la tableta
    And los productos desactivados en la planilla no aparecen en la pantalla de venta

  Scenario: Planilla importada otra vez no pisa los cambios del dueño
    Given un producto importado cuyo precio cambió el dueño
    When el dueño importa la misma Planilla de productos
    Then el producto conserva el precio que puso el dueño
    And las categorías que el dueño renombró no se crean otra vez
    And el sistema indica cuántos productos omitió

  Scenario: Planilla sin códigos carga todos sus productos
    Given una Planilla de productos sin códigos
    When el dueño la importa
    Then el sistema genera un código para cada producto
    And reconoce los que ya existen por su nombre y categoría

  Scenario: Filas con problemas se informan al importar
    Given una Planilla de productos con códigos repetidos, filas sin nombre o precios que no se entienden
    When el dueño la importa
    Then el sistema carga las demás filas
    And indica cuántas no cargó y por qué

---

## Feature: Registro de ventas

  Como cajero
  Quiero registrar una orden rápidamente
  Para atender sin esperas

  Scenario: Orden confirmada queda registrada como Venta
    Given una orden con al menos un producto
    When el cajero elige la forma de pago y confirma
    Then se registra la Venta con sus productos, precios, impuestos y total
    And su estado de facturación es "SIN_FACTURA"

  Scenario: Orden en curso se conserva si Android cierra la aplicación en segundo plano
    Given una orden sin cobrar con cantidades y notas
    When el cajero abre otra aplicación y Android cierra el sistema para liberar memoria
    Then al volver encuentra la misma orden y el mismo cobro

  Scenario: Botón Atrás no borra la orden en curso
    Given una orden sin cobrar
    When el cajero pulsa Atrás
    Then vuelve a la pantalla de venta o sale de la aplicación sin perder la orden

  Scenario: Orden vacía no se puede confirmar
    Given una orden sin productos
    When el cajero intenta confirmarla
    Then no se registra ninguna Venta

  Scenario: Pago en efectivo muestra el cambio
    Given una orden de USD 3,44
    When el cajero elige efectivo e indica que recibe USD 5,00
    Then el sistema muestra un cambio de USD 1,56

  Scenario: Efectivo menor al total no permite confirmar
    Given una orden de USD 3,44
    When el cajero indica que recibe USD 2,00
    Then el sistema indica que faltan USD 1,44
    And no permite confirmar el cobro

  Scenario: Monto recibido se escribe con el teclado de la aplicación
    Given que el cajero cobra en efectivo
    When pulsa 2, 0 y 00 en el teclado numérico
    Then el sistema muestra USD 20,00 como monto recibido

  Scenario: Transferencia no pide monto recibido
    When el cajero elige transferencia
    Then el sistema pide revisar que el dinero llegó
    And permite confirmar el cobro sin indicar un monto

  Scenario: Productos más vendidos aparecen primero
    Given un menú con productos ya vendidos
    When el cajero abre la pantalla de venta
    Then ve primero los productos más vendidos
    And su orden no cambia mientras registra ventas

  Scenario: Búsqueda sin tildes encuentra el producto
    Given un producto llamado "Café pasado"
    When el cajero busca "cafe"
    Then el producto aparece en los resultados

  Scenario: Nota de un producto acompaña a la orden
    Given una orden con un producto
    When el cajero agrega la nota "sin cebolla"
    Then la nota queda asociada a ese producto

  Scenario: Venta sin internet se registra con normalidad
    Given que la tableta no tiene internet
    And la licencia está "ACTIVA" dentro del Período de gracia
    When el cajero confirma una orden
    Then la Venta se registra y la Comanda se imprime

  Scenario: Resumen del período separa lo cobrado por forma de pago
    Given ventas en efectivo y por transferencia registradas hoy
    When el dueño abre Ventas
    Then ve el total vendido, lo cobrado en efectivo y lo cobrado por transferencia
    And las ventas anuladas no suman en ningún total

  Scenario: Totales de hoy empiezan de cero a medianoche
    Given que Ventas está abierta en "Hoy"
    When pasa la medianoche
    Then los totales muestran solo las ventas del día nuevo

  Scenario: Búsqueda de venta encuentra por número o producto
    When el cajero escribe un número de venta o el nombre de un producto
    Then la lista muestra solo las ventas del período que coinciden

  Scenario: Historial extenso se muestra por páginas
    Given un período con más ventas que las que caben en una página
    When el cajero abre Ventas
    Then ve las más recientes y cuántas ventas hay en total
    And puede avanzar y retroceder de página

  Scenario: Cantidad de ventas por página se elige y se recuerda
    When el cajero elige ver 10, 20, 50 o 100 ventas por página
    Then la lista muestra esa cantidad
    And la aplicación la conserva la próxima vez que se abre

  Scenario: Filtro de ventas muestra solo las que corresponden
    When el cajero elige "Efectivo", "Transferencia", "Sin factura" o "Anuladas"
    Then la lista muestra solo esas ventas
    And los totales del período no cambian

  Scenario: Venta equivocada y sin facturar se anula con motivo
    # PROPUESTO: sin esto, un error del cajero quedaría para siempre en las ventas.
    Given una Venta en estado "SIN_FACTURA"
    When el dueño la anula e indica el motivo
    Then la Venta deja de sumar en los totales
    And sigue visible con la marca de anulada, el motivo y el usuario

---

## Feature: Impresión de comandas

  Como cajero
  Quiero imprimir la orden al confirmarla
  Para que se prepare sin dictarla

  Scenario: Venta confirmada imprime la Comanda
    Given una impresora integrada o Bluetooth configurada
    When el cajero confirma una orden
    Then se imprime la Comanda con número, hora, productos, cantidades y notas

  Scenario: Impresora no disponible conserva la Venta y avisa
    Given que la impresora está apagada, sin papel o desconectada
    When el cajero confirma una orden
    Then la Venta queda registrada
    And el sistema avisa que la Comanda no se imprimió
    And ofrece reintentar la impresión

  Scenario: Impresora sin configurar se avisa al intentar imprimir
    Given que no hay una impresora configurada
    When el cajero elige imprimir la Comanda
    Then el sistema avisa que falta configurar la impresora

  Scenario: Comanda reimpresa se identifica como copia
    Given una Venta cuya Comanda ya se imprimió
    When el cajero la reimprime
    Then la impresión muestra la palabra "COPIA"
    # Evita que se prepare dos veces la misma orden.

  Scenario: Impresión de prueba confirma la configuración
    When el dueño selecciona una impresora y pide una prueba
    Then se imprime una página de prueba

---

## Feature: Configuración tributaria del negocio

  Como dueño
  Quiero configurar mis datos tributarios
  Para emitir facturas según mi régimen

  Scenario: Modo con IVA o sin IVA aplica a todos los productos
    When el dueño elige "Con IVA" en Ajustes
    Then todos los productos llevan la tarifa general
    And al elegir "Sin IVA" ninguno la lleva

  Scenario: Cambio del Modo de IVA solo afecta a ventas nuevas
    Given un negocio con ventas registradas
    When el dueño cambia el Modo de IVA
    Then los precios finales y las ventas anteriores no cambian
    And las ventas nuevas usan el IVA que corresponde

  Scenario: Datos tributarios completos habilitan la facturación
    When el dueño registra RUC, razón social, dirección, régimen, establecimiento, Punto de emisión y certificado
    Then la opción "Generar factura" queda habilitada

  Scenario: Negocio que ya facturaba continúa su numeración
    Given un negocio que ya emitió facturas con su Punto de emisión
    When el dueño indica el último número emitido
    Then la siguiente Factura usa el número consecutivo

  Scenario: Condiciones especiales del negocio aparecen en la Factura
    When el dueño indica si lleva contabilidad, si es contribuyente especial o si es agente de retención
    Then cada Factura incluye los datos que correspondan

  Scenario: Negocio sin datos tributarios puede vender pero no facturar
    Given que falta el certificado o un dato tributario obligatorio
    When el cajero registra una Venta
    Then la Venta se registra
    And "Generar factura" indica qué dato falta

  Scenario: Certificado con contraseña incorrecta se rechaza
    When el dueño carga un certificado con una contraseña incorrecta
    Then el sistema no lo guarda e indica el problema

  Scenario: Certificado próximo a caducar genera un aviso
    Given un certificado que caduca en 30 días o menos
    When el dueño abre el sistema
    Then ve la fecha de caducidad y la necesidad de renovarlo

  Scenario: Negocio RIMPE incluye su leyenda en la Factura
    Given un negocio configurado como RIMPE Emprendedor o RIMPE Negocio Popular
    When se genera una Factura
    Then el XML y el RIDE incluyen la leyenda que corresponde a su régimen

  Scenario: Nueva tarifa de IVA se aplica sin actualizar la aplicación
    When el dueño registra una tarifa con su porcentaje y código del SRI
    Then puede asignarla a productos y categorías
    And las ventas anteriores conservan su tarifa original

  Scenario: Precio con IVA incluido se desglosa al facturar
    Given que el negocio definió que sus precios incluyen IVA
    And un producto de USD 5.00 con tarifa de 15 %
    When se genera la Factura
    Then la base es USD 4.35, el IVA USD 0.65 y el total USD 5.00

  Scenario: Ambiente de pruebas se distingue del de producción
    Given que el negocio está configurado en ambiente de pruebas
    When se genera una Factura
    Then se envía al ambiente de pruebas del SRI
    And la pantalla y el RIDE indican que no tiene validez tributaria

---

## Feature: Generación de la factura electrónica

  Como cajero o dueño
  Quiero generar la factura de una venta cuando lo decida
  Para entregarla sin detener la atención

  Background:
    Given un negocio con sus datos tributarios completos
    And una Venta en estado "SIN_FACTURA"

  Scenario: Factura con comprador identificado se firma y se envía
    When el usuario ingresa los datos del comprador y pulsa "Generar factura"
    Then el sistema asigna el siguiente secuencial del Punto de emisión
    And genera la Clave de acceso y el XML firmado
    And guarda el XML en la tableta antes de enviarlo
    And la Venta pasa a "PENDIENTE_ENVIO"

  Scenario: Consumidor final hasta USD 50 se confirma antes de emitir
    Given que el total de la Venta es de USD 50.00 o menos
    When el usuario elige "Consumidor final"
    Then el sistema advierte que esa Factura no podrá anularse
    And solo la genera si el usuario confirma

  Scenario: Consumidor final sobre USD 50 exige identificar al comprador
    Given que el total de la Venta supera el límite configurado de USD 50.00
    When el usuario elige "Consumidor final"
    Then el sistema no genera la Factura y pide los datos del comprador
    And la Venta permanece en "SIN_FACTURA"

  Scenario: Cédula o RUC inválido impide generar la Factura
    When el usuario ingresa una cédula o un RUC con formato inválido
    Then el sistema señala el error y no consume un secuencial

  Scenario: XML que no cumple el esquema no se envía
    When el XML generado no pasa la validación contra el XSD del SRI
    Then el sistema no lo envía y muestra el motivo

  Scenario: Doble pulsación genera una sola Factura
    When el usuario pulsa "Generar factura" dos veces seguidas
    Then existe una sola Factura para esa Venta

  Scenario: Factura incluye el RUC del proveedor del sistema
    When se genera una Factura
    Then su información adicional contiene el campo "RUC Proveedor" con el RUC del Proveedor

---

## Feature: Envío al SRI y seguimiento

  Como cajero o dueño
  Quiero saber qué pasó con cada factura
  Para corregir las que tengan problemas

  Scenario: Factura recibida espera la autorización en segundo plano
    Given una Factura en estado "PENDIENTE_ENVIO"
    When el SRI responde que fue recibida
    Then la Venta pasa a "EN_PROCESAMIENTO"
    And el cajero puede seguir vendiendo mientras se consulta la respuesta

  Scenario: Factura aceptada guarda la respuesta del SRI
    Given una Factura en estado "EN_PROCESAMIENTO"
    When el SRI responde que está autorizada
    Then la Venta pasa a "AUTORIZADA"
    And se guardan el XML autorizado y la fecha de autorización

  Scenario: Factura generada sin internet se envía al recuperar la conexión
    Given una Factura en estado "PENDIENTE_ENVIO" y la tableta sin internet
    When vuelve la conexión
    Then el sistema la envía con la misma Clave de acceso
    # La decisión de facturar ya fue tomada por una persona; esto solo completa el envío.

  Scenario: Envío sin respuesta se consulta antes de reenviar
    Given una Factura enviada cuya respuesta no llegó
    When el sistema reintenta
    Then primero consulta la autorización con su Clave de acceso
    And solo la reenvía si el SRI no la tiene registrada

  Scenario: Factura en procesamiento no se reenvía
    Given una Factura en estado "EN_PROCESAMIENTO"
    When pasa el tiempo de espera configurado
    Then el sistema solo consulta su autorización y NO la reenvía

  Scenario: Factura devuelta se corrige sin cambiar su numeración
    Given una Factura en estado "DEVUELTA" o "NO_AUTORIZADA"
    When el usuario corrige el dato y la reenvía
    Then conserva el mismo secuencial y la misma Clave de acceso
    And la Venta pasa a "PENDIENTE_ENVIO"

  Scenario: Motivo del rechazo se muestra en lenguaje claro
    When el SRI rechaza una Factura
    Then el usuario ve una explicación y la acción sugerida
    And puede consultar el código y el mensaje original del SRI

  Scenario: Ventas sin facturar y facturas con problemas quedan a la vista
    Given ventas en "SIN_FACTURA", "PENDIENTE_ENVIO", "DEVUELTA" o "NO_AUTORIZADA"
    When el usuario abre la pantalla principal
    Then ve cuántas hay en cada estado y puede abrir la lista

---

## Feature: Entrega y conservación de la factura

  Como dueño
  Quiero entregar y conservar cada factura
  Para responder al cliente y al SRI

  Scenario: RIDE se imprime con su Clave de acceso
    Given una Venta con Factura generada
    When el usuario pide imprimirla
    Then se imprime el RIDE con los datos del negocio, el comprador, los productos, los impuestos y la Clave de acceso

  Scenario: Factura autorizada se envía al correo del comprador
    Given un comprador con correo registrado
    When su Factura pasa a "AUTORIZADA"
    Then recibe el XML y el RIDE por correo

  Scenario: Fallo del correo no altera la Factura
    Given una Venta en estado "AUTORIZADA"
    When falla el envío del correo
    Then la Venta sigue en "AUTORIZADA"
    And el usuario puede reenviar el correo

---

## Feature: Respaldo y restauración

  Como dueño
  Quiero respaldar mis datos
  Para no perderlos si la tableta se daña o la roban

  # PROPUESTO: toda la Feature. Al no guardar nada en la nube, perder la tableta
  # significa perder ventas y facturas que deben conservarse durante años.

  Scenario: Respaldo cifrado se guarda donde elige el dueño
    When el dueño crea un respaldo y elige el destino
    Then se genera un archivo cifrado con una contraseña del dueño
    And el Proveedor no recibe ninguna copia

  Scenario: Falta de respaldo reciente genera un aviso
    Given que pasaron más días que los configurados desde el último respaldo
    When el dueño abre el sistema
    Then ve un aviso con la fecha del último respaldo

  Scenario: Restauración exige confirmar la numeración antes de facturar
    Given una tableta con un respaldo recién restaurado
    When el dueño intenta generar la primera Factura
    Then el sistema pide confirmar el último secuencial usado
    # El respaldo puede ser anterior a las últimas facturas y repetiría números.

---

## Feature: Usuarios y permisos

  Como dueño
  Quiero separar lo que puede hacer cada usuario
  Para proteger la configuración y los precios

  Scenario: Cajero vende y factura pero no configura
    Given un usuario con rol Cajero
    When ingresa al sistema
    Then puede registrar ventas, imprimir y generar facturas
    And NO puede modificar el menú, los impuestos ni el certificado

  Scenario: Acciones sensibles registran a su autor
    When un usuario anula una Venta, cambia un precio o genera una Factura
    Then queda registrado quién lo hizo y cuándo

---

## Feature: Control de licencia en la tableta

  Como sistema
  Quiero verificar la licencia del negocio
  Para permitir el uso solo a negocios activos

  Scenario: Código de activación válido vincula la tableta
    Given un negocio con licencia "ACTIVA"
    When el dueño ingresa su código de activación
    Then la tableta queda vinculada y habilitada

  Scenario: Verificación de licencia no envía datos comerciales
    When la tableta verifica su licencia
    Then envía solo los identificadores del negocio y del dispositivo, y la versión de la aplicación

  Scenario: Sin conexión se sigue vendiendo durante el Período de gracia
    Given una licencia "ACTIVA" verificada dentro del Período de gracia
    When la tableta no puede verificarla
    Then el sistema funciona con normalidad

  Scenario: Período de gracia vencido impide ventas nuevas
    Given que el Período de gracia terminó sin una verificación
    When el cajero intenta registrar una Venta
    Then el sistema no la permite y pide conectarse a internet
    And el aviso se mostró desde días antes del vencimiento

  Scenario: Licencia suspendida conserva el acceso a los datos
    # PROPUESTO: el negocio debe poder cumplir con el SRI aunque deje de pagar el sistema.
    Given una licencia "SUSPENDIDA"
    When el dueño abre el sistema
    Then NO puede registrar ventas nuevas
    And puede consultar, respaldar y terminar el envío de facturas ya generadas

  Scenario: Cambio de la hora de la tableta no extiende la licencia
    Given una licencia ya verificada
    When alguien retrasa la fecha de la tableta
    Then el Período de gracia no se extiende

---

## Feature: Panel externo de licencias

  Como proveedor
  Quiero activar y suspender negocios desde un panel
  Para controlar quién usa el sistema

  Scenario: Negocio nuevo recibe un código de activación
    When el Proveedor registra un negocio con nombre, RUC y contacto
    Then la licencia queda "ACTIVA"
    And se genera un código de activación

  Scenario: Negocio suspendido pierde el acceso en la siguiente verificación
    Given un negocio con licencia "ACTIVA"
    When el Proveedor la suspende
    Then la licencia pasa a "SUSPENDIDA"
    And la tableta aplica el cambio la próxima vez que se conecta

  Scenario: Negocio reactivado recupera el acceso con sus datos
    Given un negocio con licencia "SUSPENDIDA"
    When el Proveedor la reactiva
    And la tableta se conecta
    Then puede volver a vender con todos sus datos anteriores

  Scenario: Tableta reemplazada libera su lugar
    Given un negocio con una tableta dañada
    When el Proveedor desvincula ese dispositivo
    Then el negocio puede activar otra tableta

  Scenario: Persona sin autorización no accede al panel
    When alguien sin cuenta de Proveedor intenta entrar al panel
    Then no ve ningún negocio

---

## Apéndice A — Alcance futuro (contexto, no comportamiento)

| Fase | Funcionalidad | Qué se deja listo en el MVP |
|---|---|---|
| 2 | Notas de crédito | Modelo de comprobantes con tipo, no solo facturas |
| 2 | Dos cajas sincronizadas en un local | Identificadores únicos; cada caja con su Punto de emisión y numeración |
| 2 | Planes y módulos desde el panel | La licencia admite una lista de módulos |
| 3 | Control de stock | Ventas con detalle por producto |
| 3 | Mesas, cuentas abiertas y estados de pedido | Venta separada de la Factura |

**Dos cajas sin nube:** se sincronizarían por la red local, con una tableta como principal. Es la función futura más compleja y conviene especificarla aparte.

**Fuera de alcance:** recetas y merma.

## Apéndice B — Stack de referencia (contexto, no comportamiento)

| Capa | Herramienta propuesta |
|---|---|
| Aplicación | Android nativo con Kotlin, compatible con Android 11 |
| Datos locales | SQLite mediante Room |
| Certificado | Archivo `.p12` cifrado con una clave de Android Keystore |
| Tareas en segundo plano | WorkManager |
| Impresión | Interfaz común con dos adaptadores: SDK del fabricante y ESC/POS por Bluetooth |
| Licencias | Supabase: base de datos, autenticación y una función que firma la licencia |
| Panel | Aplicación web pequeña conectada a Supabase |

**Por qué nativo y no web empaquetada:** con los datos en la tableta, casi todo el trabajo es local (impresora, firma, base de datos y envíos en segundo plano), y el panel comparte muy poco código con la aplicación.

**Licencia firmada:** el servidor entrega una licencia con vencimiento y firma digital. La tableta la comprueba sin internet con una clave pública. La clave privada y las claves de administrador de Supabase nunca van dentro de la aplicación.

## Apéndice C — Contexto legal y tributario (contexto, no comportamiento)

1. **Facturar después de vender** — es posible en el sistema, pero expone al negocio a sanciones.
2. **Registro de proveedor** — quien comercializa el sistema debe constar en el registro del SRI.
3. **Habilitación de cada negocio** — requiere certificado, autorización de pruebas y producción, y convenio de débito.
4. **IVA en restaurantes** — la comida preparada lleva 15 % en el régimen general. La excepción habitual es el negocio popular RIMPE, no el restaurante.
5. **Notas de venta** — el MVP no las emite.
6. **Conservación** — los comprobantes se guardan siete años.

> Este apéndice requiere validación de un contador o del SRI. El documento no la reemplaza.

## Apéndice D — Puntos abiertos / a confirmar

> El orden de trabajo y lo que falta para entregar está en [Pendientes.md](Pendientes.md).

**Del negocio**
- ¿Cuál es el régimen tributario de cada cliente? De él dependen la tarifa y la leyenda de sus facturas.
- ¿Hace falta indicar a qué cocina va cada producto?
- ¿Se cobra el 10 % de servicio en algún negocio?
- ¿Cuántos días dura el Período de gracia? Propuesta: 7.
- ¿Se aceptan los elementos marcados como `# PROPUESTO`?
- ¿Las notas de crédito pueden esperar a la fase 2? Sin ellas, las anulaciones se hacen en el portal del SRI y solo hasta el día 7 del mes siguiente.

**Técnicos**
- Marca y modelo de la tableta, y SDK de su impresora.
- Viabilidad de la firma XAdES-BES en Android.
- Cuenta desde la que se envían los correos a los compradores.

**Con el SRI o un contador**
- Transmisión tardía de una factura firmada sin internet.
- Fecha de emisión al facturar una venta de un día anterior.
- Registro de un proveedor nuevo, vencido el plazo inicial.
- Tarifa de IVA de un negocio popular que emite factura electrónica.
