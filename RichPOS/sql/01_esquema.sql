-- RichPOS: base de datos de los módulos 01 a 05
SET NAMES utf8mb4;
DROP DATABASE IF EXISTS richpos;
CREATE DATABASE richpos CHARACTER SET utf8mb4 COLLATE utf8mb4_spanish_ci;
USE richpos;

CREATE TABLE usuario (
  id_usuario INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del usuario.',
  nombre_usuario VARCHAR(30) NOT NULL COMMENT 'Nombre de ingreso al sistema.',
  contrasena_hash VARCHAR(60) NOT NULL COMMENT 'Contraseña cifrada con BCrypt.',
  rol VARCHAR(25) NOT NULL COMMENT 'Rol: Administrador, Atención al Cliente, Área Operativa, Domiciliario, Contabilidad y Finanzas.',
  activo TINYINT(1) NOT NULL COMMENT '1 activo, 0 inactivo.',
  PRIMARY KEY (id_usuario),
  UNIQUE KEY uq_usuario_nombre_usuario (nombre_usuario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE cliente (
  id_cliente INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del cliente.',
  nombre VARCHAR(80) NOT NULL COMMENT 'Nombre o razón social.',
  tipo_persona VARCHAR(10) NOT NULL COMMENT 'Natural o Jurídica.',
  telefono CHAR(10) NOT NULL COMMENT 'Teléfono de contacto.',
  direccion VARCHAR(120) COMMENT 'Dirección habitual.',
  PRIMARY KEY (id_cliente)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE producto (
  id_producto INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del producto.',
  nombre VARCHAR(50) NOT NULL COMMENT 'Nombre del producto (pollo entero, pechuga, pierna pernil, alas, menudencias).',
  precio_kg DECIMAL(10,2) NOT NULL COMMENT 'Precio de venta por kg (lo administra el módulo 04).',
  stock_actual_kg DECIMAL(8,2) NOT NULL COMMENT 'Existencia actual; redundancia controlada del saldo del kardex para consultas rápidas.',
  stock_minimo_kg DECIMAL(8,2) NOT NULL COMMENT 'Stock mínimo configurado.',
  fecha_ultimo_mov DATETIME COMMENT 'Fecha del último movimiento.',
  activo TINYINT(1) NOT NULL COMMENT '1 activo, 0 inactivo.',
  margen_minimo_pct DECIMAL(5,1) NOT NULL DEFAULT 15.0 COMMENT 'Margen mínimo sobre el costo en porcentaje (valor inicial 15,0).',
  PRIMARY KEY (id_producto),
  UNIQUE KEY uq_producto_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pedido (
  id_pedido INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del pedido.',
  id_cliente INT NOT NULL COMMENT 'Cliente que solicita (módulo 01).',
  id_usuario INT NOT NULL COMMENT 'Usuario de Atención al Cliente que registra.',
  fecha DATETIME NOT NULL COMMENT 'Fecha y hora de registro.',
  total DECIMAL(10,2) NOT NULL COMMENT 'Total calculado del pedido.',
  medio_pago VARCHAR(15) COMMENT 'Efectivo o Transferencia cuando el pedido se paga al registrar.',
  estado VARCHAR(20) NOT NULL COMMENT 'Solicitado, Registrado, Confirmado, En preparación, Despachado, Entregado, Cancelado.',
  estado_pago VARCHAR(12) NOT NULL COMMENT 'Pagado o Pendiente.',
  metodo_entrega VARCHAR(12) NOT NULL COMMENT 'Domicilio o Local.',
  direccion_entrega VARCHAR(120) COMMENT 'Dirección cuando el método es Domicilio.',
  PRIMARY KEY (id_pedido),
  CONSTRAINT fk_pedido_id_cliente FOREIGN KEY (id_cliente) REFERENCES cliente (id_cliente) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pedido_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE detalle_pedido (
  id_detalle INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la línea.',
  id_pedido INT NOT NULL COMMENT 'Pedido al que pertenece.',
  id_producto INT NOT NULL COMMENT 'Producto solicitado.',
  peso_kg DECIMAL(6,2) NOT NULL COMMENT 'Peso real pesado en kg.',
  precio_kg DECIMAL(10,2) NOT NULL COMMENT 'Precio vigente copiado al registrar.',
  subtotal DECIMAL(10,2) NOT NULL COMMENT 'peso_kg × precio_kg.',
  descuento DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT 'Descuento por promoción de la línea (redundancia controlada de pedido_promocion; 0 si no tiene).',
  PRIMARY KEY (id_detalle),
  CONSTRAINT fk_detalle_pedido_id_pedido FOREIGN KEY (id_pedido) REFERENCES pedido (id_pedido) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_detalle_pedido_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comanda (
  id_comanda INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador autoincremental de la comanda.',
  consecutivo VARCHAR(20) NOT NULL COMMENT 'Código COM-AAAAMMDD-NNN.',
  id_pedido INT NOT NULL COMMENT 'Pedido que origina la comanda (pedido.id_pedido).',
  id_usuario_genera INT NOT NULL COMMENT 'Usuario de Atención al Cliente que la genera.',
  id_usuario_prepara INT COMMENT 'Usuario del Área Operativa que la recibe.',
  fecha_generacion DATETIME NOT NULL COMMENT 'Fecha y hora de generación.',
  hora_inicio DATETIME COMMENT 'Fecha y hora en que se recibe para preparar.',
  estado VARCHAR(20) NOT NULL COMMENT 'Generada, En preparación, Lista, Anulada.',
  PRIMARY KEY (id_comanda),
  UNIQUE KEY uq_comanda_consecutivo (consecutivo),
  CONSTRAINT fk_comanda_id_pedido FOREIGN KEY (id_pedido) REFERENCES pedido (id_pedido) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_comanda_id_usuario_genera FOREIGN KEY (id_usuario_genera) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_comanda_id_usuario_prepara FOREIGN KEY (id_usuario_prepara) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE paquete (
  id_paquete INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del paquete.',
  id_pedido INT NOT NULL COMMENT 'Pedido al que corresponde.',
  tipo_empaque VARCHAR(15) NOT NULL COMMENT 'Bandeja o Bolsa.',
  codigo_rotulo VARCHAR(20) COMMENT 'Código PAQ-AAAAMMDD-NNN del rótulo.',
  valor_cobrar DECIMAL(10,2) NOT NULL COMMENT 'Saldo a cobrar copiado al rotular (redundancia controlada para el domiciliario).',
  fecha_empaque DATETIME NOT NULL COMMENT 'Fecha y hora de empaque.',
  estado VARCHAR(20) NOT NULL COMMENT 'Empacado, Rotulado, En zona de despacho, Asignado, Despachado, Entregado, En ajuste.',
  PRIMARY KEY (id_paquete),
  UNIQUE KEY uq_paquete_codigo_rotulo (codigo_rotulo),
  CONSTRAINT fk_paquete_id_pedido FOREIGN KEY (id_pedido) REFERENCES pedido (id_pedido) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE corte (
  id_corte INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del corte.',
  id_comanda INT NOT NULL COMMENT 'Comanda a la que pertenece.',
  id_producto INT NOT NULL COMMENT 'Producto del que se obtiene.',
  id_paquete INT COMMENT 'Paquete en el que se empaca.',
  cantidad INT NOT NULL COMMENT 'Número de presas seleccionadas.',
  especificacion VARCHAR(30) COMMENT 'Entero, en presas, trocitos, filete.',
  peso_kg DECIMAL(6,2) COMMENT 'Peso porcionado en kg.',
  temperatura DECIMAL(4,1) COMMENT 'Temperatura verificada en °C.',
  estado VARCHAR(20) NOT NULL COMMENT 'Seleccionado, Porcionado, Conforme, No conforme, Descartado, Empacado.',
  PRIMARY KEY (id_corte),
  CONSTRAINT fk_corte_id_comanda FOREIGN KEY (id_comanda) REFERENCES comanda (id_comanda) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_corte_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_corte_id_paquete FOREIGN KEY (id_paquete) REFERENCES paquete (id_paquete) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE domiciliario (
  id_domiciliario INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del domiciliario.',
  id_usuario INT NOT NULL COMMENT 'Usuario con rol Domiciliario.',
  documento VARCHAR(10) NOT NULL COMMENT 'Documento de identidad (6 a 10 dígitos).',
  nombres VARCHAR(80) NOT NULL COMMENT 'Nombres y apellidos.',
  telefono CHAR(10) NOT NULL COMMENT 'Teléfono celular.',
  tipo_vehiculo VARCHAR(12) NOT NULL COMMENT 'Moto o Bicicleta.',
  placa VARCHAR(6) COMMENT 'Placa del vehículo (obligatoria en moto).',
  estado VARCHAR(12) NOT NULL COMMENT 'Disponible, En ruta, Inactivo.',
  fecha_registro DATETIME NOT NULL COMMENT 'Fecha de registro.',
  PRIMARY KEY (id_domiciliario),
  UNIQUE KEY uq_domiciliario_id_usuario (id_usuario),
  UNIQUE KEY uq_domiciliario_documento (documento),
  CONSTRAINT fk_domiciliario_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE entrega (
  id_entrega INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la entrega.',
  id_paquete INT NOT NULL COMMENT 'Paquete asignado.',
  id_domiciliario INT NOT NULL COMMENT 'Domiciliario responsable.',
  id_usuario_asigna INT NOT NULL COMMENT 'Usuario que realiza la asignación.',
  fecha_asignacion DATETIME NOT NULL COMMENT 'Fecha y hora de asignación.',
  hora_salida DATETIME COMMENT 'Hora de despacho.',
  hora_entrega DATETIME COMMENT 'Hora de entrega.',
  intento TINYINT(1) NOT NULL COMMENT 'Número de intento (1 a 3).',
  estado VARCHAR(15) NOT NULL COMMENT 'Asignada, En ruta, Entregada, Con novedad, Cerrada.',
  PRIMARY KEY (id_entrega),
  CONSTRAINT fk_entrega_id_paquete FOREIGN KEY (id_paquete) REFERENCES paquete (id_paquete) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_entrega_id_domiciliario FOREIGN KEY (id_domiciliario) REFERENCES domiciliario (id_domiciliario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_entrega_id_usuario_asigna FOREIGN KEY (id_usuario_asigna) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE cobro_entrega (
  id_cobro INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del cobro.',
  id_entrega INT NOT NULL COMMENT 'Entrega en la que se cobra.',
  medio_pago VARCHAR(15) NOT NULL COMMENT 'Efectivo o Transferencia.',
  valor_saldo DECIMAL(10,2) NOT NULL COMMENT 'Saldo pendiente al momento del cobro.',
  valor_recibido DECIMAL(10,2) NOT NULL COMMENT 'Valor entregado por el cliente.',
  cambio DECIMAL(10,2) NOT NULL COMMENT 'Valor devuelto (solo efectivo).',
  comprobante VARCHAR(20) COMMENT 'Número de comprobante de transferencia.',
  fecha_cobro DATETIME NOT NULL COMMENT 'Fecha y hora del cobro.',
  liquidado TINYINT(1) NOT NULL COMMENT '1 si ya se incluyó en una liquidación.',
  PRIMARY KEY (id_cobro),
  UNIQUE KEY uq_cobro_entrega_id_entrega (id_entrega),
  CONSTRAINT fk_cobro_entrega_id_entrega FOREIGN KEY (id_entrega) REFERENCES entrega (id_entrega) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE novedad_entrega (
  id_novedad INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la novedad.',
  id_entrega INT NOT NULL COMMENT 'Entrega afectada.',
  tipo VARCHAR(25) NOT NULL COMMENT 'Cliente ausente, Dirección incorrecta, Rechazo del producto, Otro.',
  descripcion VARCHAR(250) NOT NULL COMMENT 'Detalle de la novedad (mínimo 10 caracteres).',
  fecha_novedad DATETIME NOT NULL COMMENT 'Fecha y hora del reporte.',
  estado VARCHAR(15) NOT NULL COMMENT 'Abierta o Gestionada.',
  PRIMARY KEY (id_novedad),
  CONSTRAINT fk_novedad_entrega_id_entrega FOREIGN KEY (id_entrega) REFERENCES entrega (id_entrega) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE proveedor (
  id_proveedor INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del proveedor.',
  nit VARCHAR(15) NOT NULL COMMENT 'NIT del proveedor.',
  razon_social VARCHAR(80) NOT NULL COMMENT 'Nombre o razón social.',
  PRIMARY KEY (id_proveedor),
  UNIQUE KEY uq_proveedor_nit (nit)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE orden_compra (
  id_orden INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la orden (Sprint 1).',
  id_proveedor INT NOT NULL COMMENT 'Proveedor de la orden.',
  valor_total DECIMAL(12,2) NOT NULL COMMENT 'Valor total.',
  estado VARCHAR(15) NOT NULL COMMENT 'Generada, Aprobada, Ajustada, Enviada, Recibida, Cerrada.',
  PRIMARY KEY (id_orden),
  CONSTRAINT fk_orden_compra_id_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedor (id_proveedor) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ubicacion_almacen (
  id_ubicacion INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la ubicación.',
  nombre VARCHAR(30) NOT NULL COMMENT 'Nevera o estante (por ejemplo, Nevera 1).',
  activa TINYINT(1) NOT NULL COMMENT '1 activa, 0 inactiva.',
  PRIMARY KEY (id_ubicacion),
  UNIQUE KEY uq_ubicacion_almacen_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE lote (
  id_lote INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del lote.',
  codigo VARCHAR(16) NOT NULL COMMENT 'Código LOT-AAAAMMDD-NN.',
  id_orden INT NOT NULL COMMENT 'Orden de compra que se recibe.',
  id_usuario INT NOT NULL COMMENT 'Usuario que recibe.',
  id_ubicacion INT COMMENT 'Ubicación de almacenamiento.',
  numero_factura VARCHAR(20) NOT NULL COMMENT 'Número de factura del proveedor.',
  fecha_llegada DATETIME NOT NULL COMMENT 'Fecha y hora de llegada.',
  temperatura_vehiculo DECIMAL(4,1) NOT NULL COMMENT 'Temperatura del vehículo en °C.',
  temperatura_recepcion DECIMAL(4,1) COMMENT 'Temperatura medida al verificar frescura.',
  color VARCHAR(20) COMMENT 'Rosado uniforme, Pálido, Con manchas.',
  olor VARCHAR(10) COMMENT 'Normal o Anormal.',
  estado VARCHAR(15) NOT NULL COMMENT 'Recibido, Aceptado, Rechazado, Pesado, Ingresado.',
  PRIMARY KEY (id_lote),
  UNIQUE KEY uq_lote_codigo (codigo),
  CONSTRAINT fk_lote_id_orden FOREIGN KEY (id_orden) REFERENCES orden_compra (id_orden) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_lote_id_ubicacion FOREIGN KEY (id_ubicacion) REFERENCES ubicacion_almacen (id_ubicacion) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_lote_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE detalle_lote (
  id_detalle_lote INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del detalle.',
  id_lote INT NOT NULL COMMENT 'Lote al que pertenece.',
  id_producto INT NOT NULL COMMENT 'Producto pesado.',
  peso_kg DECIMAL(8,2) NOT NULL COMMENT 'Peso real registrado en báscula.',
  PRIMARY KEY (id_detalle_lote),
  CONSTRAINT fk_detalle_lote_id_lote FOREIGN KEY (id_lote) REFERENCES lote (id_lote) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_detalle_lote_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE factura (
  id_factura INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la factura.',
  numero VARCHAR(20) NOT NULL COMMENT 'Número de la factura del proveedor.',
  id_lote INT NOT NULL COMMENT 'Lote que respalda.',
  id_proveedor INT NOT NULL COMMENT 'Proveedor que factura.',
  valor_total DECIMAL(12,2) NOT NULL COMMENT 'Valor total facturado.',
  estado VARCHAR(15) NOT NULL COMMENT 'Registrada, Conciliada, Con diferencias, Archivada.',
  fecha_registro DATETIME NOT NULL COMMENT 'Fecha de registro.',
  ruta_archivo VARCHAR(200) COMMENT 'Ruta del soporte escaneado.',
  fecha_vencimiento DATE NOT NULL DEFAULT (CURRENT_DATE + INTERVAL 30 DAY) COMMENT 'Fecha de registro + 30 días (crédito habitual).',
  valor_pagado DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT 'Suma de los pagos registrados (redundancia controlada de pago_proveedor).',
  estado_pago VARCHAR(10) NOT NULL DEFAULT 'Pendiente' COMMENT 'Pendiente, Abonada o Pagada.',
  PRIMARY KEY (id_factura),
  UNIQUE KEY uq_factura_id_lote (id_lote),
  CONSTRAINT fk_factura_id_lote FOREIGN KEY (id_lote) REFERENCES lote (id_lote) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_factura_id_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedor (id_proveedor) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE detalle_factura (
  id_detalle_factura INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del detalle.',
  id_factura INT NOT NULL COMMENT 'Factura a la que pertenece.',
  id_producto INT NOT NULL COMMENT 'Producto facturado.',
  kilos_facturados DECIMAL(8,2) NOT NULL COMMENT 'Kilos según factura.',
  valor_kg DECIMAL(10,2) NOT NULL COMMENT 'Costo por kg.',
  diferencia_kg DECIMAL(8,2) NOT NULL COMMENT 'Kilos facturados menos kilos pesados.',
  PRIMARY KEY (id_detalle_factura),
  CONSTRAINT fk_detalle_factura_id_factura FOREIGN KEY (id_factura) REFERENCES factura (id_factura) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_detalle_factura_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE movimiento_inventario (
  id_movimiento INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del movimiento.',
  id_producto INT NOT NULL COMMENT 'Producto afectado.',
  id_usuario INT NOT NULL COMMENT 'Usuario que registra.',
  tipo VARCHAR(10) NOT NULL COMMENT 'ENTRADA, SALIDA, MERMA, AJUSTE.',
  cantidad_kg DECIMAL(8,2) NOT NULL COMMENT 'Kilos del movimiento (positivo).',
  saldo_kg DECIMAL(8,2) NOT NULL COMMENT 'Saldo después del movimiento (redundancia para el kardex).',
  costo_kg DECIMAL(10,2) COMMENT 'Costo por kg en entradas.',
  documento_origen VARCHAR(10) NOT NULL COMMENT 'LOTE, PAQUETE, MERMA o AJUSTE.',
  id_referencia INT NOT NULL COMMENT 'Identificador del documento de origen.',
  fecha DATETIME NOT NULL COMMENT 'Fecha y hora del movimiento.',
  PRIMARY KEY (id_movimiento),
  KEY idx_mov_producto_fecha (id_producto, fecha),
  CONSTRAINT fk_movimiento_inventario_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_movimiento_inventario_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE merma (
  id_merma INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la merma.',
  id_producto INT NOT NULL COMMENT 'Producto perdido.',
  id_lote INT COMMENT 'Lote de origen, si se conoce.',
  id_usuario INT NOT NULL COMMENT 'Usuario que registra.',
  peso_kg DECIMAL(8,2) NOT NULL COMMENT 'Kilos perdidos.',
  motivo VARCHAR(25) NOT NULL COMMENT 'Deterioro, Vencimiento, Sustitución de pieza, Otro.',
  descripcion VARCHAR(200) COMMENT 'Obligatoria si el motivo es Otro.',
  estado VARCHAR(15) NOT NULL COMMENT 'Registrada, Pendiente, Aprobada.',
  fecha DATETIME NOT NULL COMMENT 'Fecha y hora.',
  PRIMARY KEY (id_merma),
  CONSTRAINT fk_merma_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_merma_id_lote FOREIGN KEY (id_lote) REFERENCES lote (id_lote) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_merma_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE alerta_stock (
  id_alerta INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la alerta.',
  id_producto INT NOT NULL COMMENT 'Producto en alerta.',
  stock_detectado DECIMAL(8,2) NOT NULL COMMENT 'Stock al generar la alerta.',
  stock_minimo DECIMAL(8,2) NOT NULL COMMENT 'Mínimo vigente al generar la alerta.',
  cantidad_sugerida DECIMAL(8,2) NOT NULL COMMENT '(2 × mínimo) − stock.',
  estado VARCHAR(10) NOT NULL COMMENT 'Activa, Atendida, Cerrada.',
  fecha_generacion DATETIME NOT NULL COMMENT 'Fecha de generación.',
  fecha_cierre DATETIME COMMENT 'Fecha de cierre.',
  PRIMARY KEY (id_alerta),
  CONSTRAINT fk_alerta_stock_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE precio_producto (
  id_precio INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del precio.',
  id_producto INT NOT NULL COMMENT 'Producto al que corresponde.',
  id_usuario INT NOT NULL COMMENT 'Usuario que registra el precio.',
  precio_kg DECIMAL(10,2) NOT NULL COMMENT 'Precio de venta por kg (múltiplo de $100).',
  costo_ref_kg DECIMAL(10,2) COMMENT 'Último costo por kg al registrar el precio.',
  margen_pct DECIMAL(5,1) COMMENT 'Margen sobre el costo de referencia.',
  fecha_inicio DATE NOT NULL COMMENT 'Fecha desde la que aplica.',
  fecha_fin DATETIME COMMENT 'Fecha y hora en que dejó de ser vigente.',
  fecha_registro DATETIME NOT NULL COMMENT 'Fecha y hora de registro.',
  estado VARCHAR(12) NOT NULL COMMENT 'Programado, Vigente, Histórico, Anulado.',
  PRIMARY KEY (id_precio),
  CONSTRAINT fk_precio_producto_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_precio_producto_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE promocion (
  id_promocion INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la promoción.',
  codigo VARCHAR(10) NOT NULL COMMENT 'Código PROMO-NNN.',
  nombre VARCHAR(60) NOT NULL COMMENT 'Nombre comercial de la promoción.',
  id_producto INT NOT NULL COMMENT 'Producto en promoción.',
  tipo VARCHAR(16) NOT NULL COMMENT 'Porcentaje o Precio especial.',
  valor DECIMAL(10,2) NOT NULL COMMENT 'Porcentaje de descuento o precio especial por kg.',
  peso_minimo_kg DECIMAL(5,2) NOT NULL COMMENT 'Peso mínimo de la línea para aplicar.',
  fecha_inicio DATE NOT NULL COMMENT 'Inicio de la vigencia.',
  fecha_fin DATE NOT NULL COMMENT 'Fin de la vigencia.',
  id_usuario_crea INT NOT NULL COMMENT 'Administrador que la crea.',
  id_usuario_decide INT COMMENT 'Usuario de Contabilidad que la aprueba o rechaza.',
  motivo_rechazo VARCHAR(200) COMMENT 'Motivo cuando se rechaza o cancela.',
  fecha_creacion DATETIME NOT NULL COMMENT 'Fecha y hora de creación.',
  estado VARCHAR(12) NOT NULL COMMENT 'Pendiente, Aprobada, Rechazada, Activa, Finalizada, Cancelada.',
  PRIMARY KEY (id_promocion),
  UNIQUE KEY uq_promocion_codigo (codigo),
  CONSTRAINT fk_promocion_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_promocion_id_usuario_crea FOREIGN KEY (id_usuario_crea) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_promocion_id_usuario_decide FOREIGN KEY (id_usuario_decide) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pedido_promocion (
  id_aplicacion INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la aplicación.',
  id_pedido INT NOT NULL COMMENT 'Pedido al que se aplica.',
  id_detalle INT NOT NULL COMMENT 'Línea del pedido que recibe el descuento.',
  id_promocion INT NOT NULL COMMENT 'Promoción aplicada.',
  id_usuario INT NOT NULL COMMENT 'Usuario de Atención al Cliente que la aplica.',
  descuento DECIMAL(10,2) NOT NULL COMMENT 'Valor descontado en pesos.',
  fecha DATETIME NOT NULL COMMENT 'Fecha y hora de la aplicación.',
  estado VARCHAR(10) NOT NULL COMMENT 'Aplicada o Retirada.',
  PRIMARY KEY (id_aplicacion),
  CONSTRAINT fk_pedido_promocion_id_pedido FOREIGN KEY (id_pedido) REFERENCES pedido (id_pedido) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pedido_promocion_id_detalle FOREIGN KEY (id_detalle) REFERENCES detalle_pedido (id_detalle) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pedido_promocion_id_promocion FOREIGN KEY (id_promocion) REFERENCES promocion (id_promocion) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pedido_promocion_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE lista_precios (
  id_lista INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la lista.',
  codigo VARCHAR(16) NOT NULL COMMENT 'Código LP-AAAAMMDD-NN.',
  id_usuario INT NOT NULL COMMENT 'Administrador que la publica.',
  observacion VARCHAR(200) COMMENT 'Nota para los clientes.',
  fecha_publicacion DATETIME NOT NULL COMMENT 'Fecha y hora de publicación.',
  estado VARCHAR(12) NOT NULL COMMENT 'Publicada o Reemplazada.',
  PRIMARY KEY (id_lista),
  UNIQUE KEY uq_lista_precios_codigo (codigo),
  CONSTRAINT fk_lista_precios_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE detalle_lista_precios (
  id_detalle_lista INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del detalle.',
  id_lista INT NOT NULL COMMENT 'Lista a la que pertenece.',
  id_producto INT NOT NULL COMMENT 'Producto listado.',
  precio_kg DECIMAL(10,2) NOT NULL COMMENT 'Precio vigente al publicar.',
  id_promocion INT COMMENT 'Promoción activa al publicar.',
  texto_promocion VARCHAR(80) COMMENT 'Condición de la promoción (por ejemplo, 8 % desde 2 kg).',
  PRIMARY KEY (id_detalle_lista),
  CONSTRAINT fk_detalle_lista_precios_id_lista FOREIGN KEY (id_lista) REFERENCES lista_precios (id_lista) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_detalle_lista_precios_id_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_detalle_lista_precios_id_promocion FOREIGN KEY (id_promocion) REFERENCES promocion (id_promocion) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE caja_diaria (
  id_caja INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la caja.',
  fecha DATE NOT NULL COMMENT 'Día de la caja (una por día).',
  id_usuario_apertura INT NOT NULL COMMENT 'Usuario que abre la caja.',
  base_inicial DECIMAL(10,2) NOT NULL COMMENT 'Efectivo inicial.',
  hora_apertura DATETIME NOT NULL COMMENT 'Fecha y hora de apertura.',
  id_usuario_cierre INT COMMENT 'Usuario de Contabilidad que cierra.',
  hora_cierre DATETIME COMMENT 'Fecha y hora del cierre.',
  ventas_efectivo DECIMAL(12,2) COMMENT 'Pedidos pagados en efectivo en el local.',
  cobros_efectivo DECIMAL(12,2) COMMENT 'Cobros contra entrega en efectivo.',
  gastos_efectivo DECIMAL(12,2) COMMENT 'Gastos pagados en efectivo.',
  pagos_efectivo DECIMAL(12,2) COMMENT 'Pagos a proveedores en efectivo.',
  efectivo_esperado DECIMAL(12,2) COMMENT 'Base + ventas + cobros − gastos − pagos.',
  efectivo_contado DECIMAL(12,2) COMMENT 'Efectivo contado en el arqueo.',
  total_transferencias DECIMAL(12,2) COMMENT 'Ventas y cobros por transferencia del día.',
  diferencia DECIMAL(12,2) COMMENT 'Contado − esperado.',
  observacion VARCHAR(200) COMMENT 'Obligatoria si la diferencia supera $2.000.',
  estado VARCHAR(15) NOT NULL COMMENT 'Abierta, Cerrada, Con diferencia, Aprobada.',
  PRIMARY KEY (id_caja),
  UNIQUE KEY uq_caja_diaria_fecha (fecha),
  CONSTRAINT fk_caja_diaria_id_usuario_apertura FOREIGN KEY (id_usuario_apertura) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_caja_diaria_id_usuario_cierre FOREIGN KEY (id_usuario_cierre) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE categoria_gasto (
  id_categoria INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador de la categoría.',
  nombre VARCHAR(40) NOT NULL COMMENT 'Arriendo, Servicios públicos, Nómina, Transporte, Empaques e insumos, Mantenimiento, Otros.',
  activa TINYINT(1) NOT NULL COMMENT '1 activa, 0 inactiva.',
  PRIMARY KEY (id_categoria),
  UNIQUE KEY uq_categoria_gasto_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE gasto_operativo (
  id_gasto INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del gasto (código GAS-NNNN).',
  id_categoria INT NOT NULL COMMENT 'Categoría del gasto.',
  descripcion VARCHAR(120) NOT NULL COMMENT 'Descripción del gasto.',
  valor DECIMAL(12,2) NOT NULL COMMENT 'Valor en pesos.',
  fecha_gasto DATE NOT NULL COMMENT 'Fecha en que se causó el gasto.',
  medio_pago VARCHAR(15) NOT NULL COMMENT 'Efectivo o Transferencia.',
  numero_soporte VARCHAR(20) NOT NULL COMMENT 'Número de la factura o recibo.',
  id_caja INT COMMENT 'Caja de la que sale el efectivo.',
  id_usuario_registra INT NOT NULL COMMENT 'Usuario que registra.',
  id_usuario_aprueba INT COMMENT 'Administrador que decide.',
  motivo_rechazo VARCHAR(200) COMMENT 'Motivo del rechazo.',
  fecha_registro DATETIME NOT NULL COMMENT 'Fecha y hora de registro.',
  estado VARCHAR(12) NOT NULL COMMENT 'Registrado, Pendiente, Aprobado, Rechazado.',
  PRIMARY KEY (id_gasto),
  CONSTRAINT fk_gasto_operativo_id_categoria FOREIGN KEY (id_categoria) REFERENCES categoria_gasto (id_categoria) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_gasto_operativo_id_caja FOREIGN KEY (id_caja) REFERENCES caja_diaria (id_caja) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_gasto_operativo_id_usuario_registra FOREIGN KEY (id_usuario_registra) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_gasto_operativo_id_usuario_aprueba FOREIGN KEY (id_usuario_aprueba) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pago_proveedor (
  id_pago INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del pago.',
  id_factura INT NOT NULL COMMENT 'Factura que se paga.',
  id_usuario INT NOT NULL COMMENT 'Usuario que registra.',
  id_caja INT COMMENT 'Caja del día cuando el pago es en efectivo.',
  valor DECIMAL(12,2) NOT NULL COMMENT 'Valor pagado.',
  medio_pago VARCHAR(15) NOT NULL COMMENT 'Transferencia o Efectivo.',
  comprobante VARCHAR(20) COMMENT 'Número del comprobante (obligatorio en transferencia).',
  fecha_pago DATETIME NOT NULL COMMENT 'Fecha y hora del pago.',
  PRIMARY KEY (id_pago),
  CONSTRAINT fk_pago_proveedor_id_factura FOREIGN KEY (id_factura) REFERENCES factura (id_factura) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pago_proveedor_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_pago_proveedor_id_caja FOREIGN KEY (id_caja) REFERENCES caja_diaria (id_caja) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE reporte_ventas (
  id_reporte INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del reporte.',
  codigo VARCHAR(16) NOT NULL COMMENT 'Código REP-AAAAMMDD-NN.',
  fecha_desde DATE NOT NULL COMMENT 'Inicio del periodo.',
  fecha_hasta DATE NOT NULL COMMENT 'Fin del periodo.',
  canal VARCHAR(10) NOT NULL COMMENT 'Todos, Local o Domicilio.',
  num_pedidos INT NOT NULL COMMENT 'Pedidos pagados del periodo.',
  total_bruto DECIMAL(14,2) NOT NULL COMMENT 'Suma de subtotales.',
  total_descuentos DECIMAL(14,2) NOT NULL COMMENT 'Suma de descuentos por promoción.',
  total_neto DECIMAL(14,2) NOT NULL COMMENT 'Bruto − descuentos.',
  id_usuario INT NOT NULL COMMENT 'Usuario que genera.',
  fecha_generacion DATETIME NOT NULL COMMENT 'Fecha y hora de generación.',
  PRIMARY KEY (id_reporte),
  UNIQUE KEY uq_reporte_ventas_codigo (codigo),
  CONSTRAINT fk_reporte_ventas_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE estado_resultados (
  id_estado INT NOT NULL AUTO_INCREMENT COMMENT 'Identificador del estado de resultados.',
  fecha_desde DATE NOT NULL COMMENT 'Inicio del periodo.',
  fecha_hasta DATE NOT NULL COMMENT 'Fin del periodo.',
  ventas_netas DECIMAL(14,2) NOT NULL COMMENT 'Ventas pagadas menos descuentos.',
  costo_ventas DECIMAL(14,2) NOT NULL COMMENT 'Kilos de salida por el costo promedio ponderado.',
  mermas DECIMAL(14,2) NOT NULL COMMENT 'Kilos de merma por el costo promedio ponderado.',
  gastos DECIMAL(14,2) NOT NULL COMMENT 'Gastos Registrados y Aprobados del periodo.',
  utilidad_bruta DECIMAL(14,2) NOT NULL COMMENT 'Ventas netas − costo de ventas − mermas.',
  utilidad_neta DECIMAL(14,2) NOT NULL COMMENT 'Utilidad bruta − gastos.',
  margen_neto_pct DECIMAL(5,1) NOT NULL COMMENT 'Utilidad neta ÷ ventas netas × 100.',
  id_usuario INT NOT NULL COMMENT 'Usuario que calcula.',
  fecha_calculo DATETIME NOT NULL COMMENT 'Fecha y hora del cálculo.',
  estado VARCHAR(12) NOT NULL COMMENT 'Calculado, Aprobado o Reemplazado.',
  PRIMARY KEY (id_estado),
  CONSTRAINT fk_estado_resultados_id_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
