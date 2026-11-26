-- RichPOS: base de datos de los módulos 01, 02 y 03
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
