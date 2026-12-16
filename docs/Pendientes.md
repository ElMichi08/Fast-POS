# Pendientes de Fast Post

El comportamiento esperado está en [Requisitos.MD](Requisitos.MD). Aquí solo va el orden y lo que bloquea cada punto.
Lo marcado como *propuesto* no lo ha confirmado el dueño del proyecto.

## Pedido

| Tema | Qué incluye | Qué hace falta para empezar |
|---|---|---|
| Impresiones | Comanda, recibo y reimpresión | Marca y modelo de la tableta o de la impresora |
| Facturas | Firma, envío al SRI, seguimiento y entrega al comprador | RUC y régimen del negocio, certificado `.p12` y ambiente de pruebas habilitado |
| Suscripciones | Licencia por negocio, período de gracia y panel para activar o suspender | Cuenta de Supabase, precio y días de gracia |

El `.p12` y su contraseña se cargan en la tableta. Nunca pasan por chat, correo ni repositorio.

## Antes de entregar al primer cliente

- [ ] **Respaldo y restauración.** Los datos viven solo en la tableta: si se daña o la roban, se pierde todo. Ya está especificado.
- [ ] **Cierre de caja** (*propuesto*, sin especificar). Fondo inicial, efectivo esperado, efectivo contado y diferencia.
- [ ] **Usuarios con PIN.** Hoy cualquiera puede anular ventas o cambiar precios. Ya está especificado.
- [ ] **Datos del negocio** (*propuesto* fuera de la factura). Nombre, dirección, teléfono y logo para la comanda y el recibo.
- [ ] **Firma de la aplicación.** Crear la clave de la versión final y guardarla en dos lugares: sin ella no se puede actualizar lo ya instalado.
- [ ] **Forma de actualizar.** Google Play o archivo APK, y cómo se entera el cliente.
- [ ] **Prueba en la tableta real.** Android 11 y 2 GB de RAM, con un día completo de ventas.
- [ ] **Contrato y privacidad.** Precio, soporte y tratamiento de los datos de los compradores. Conviene revisarlo con un abogado.

## Después

- [ ] Exportar ventas a Excel para el contador (*propuesto*).
- [ ] Descuentos y número de turno para llamar al cliente (*propuesto*).
- [ ] Ordenar las categorías a mano.
- [ ] Confirmar con TalkBack que se lee lo escrito en los campos.
- [ ] Lo demás está en el Apéndice A de los requisitos: notas de crédito, dos cajas sincronizadas, módulos, stock y mesas.
