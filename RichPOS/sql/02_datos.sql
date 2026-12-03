-- RichPOS: datos iniciales de prueba (contraseña de los usuarios de prueba: Rich2026*)
SET NAMES utf8mb4;
USE richpos;

INSERT INTO usuario (nombre_usuario, contrasena_hash, rol, activo) VALUES
 ('propietario',   '$2a$10$w3qUJ0wUp7CS2I9xbsdK5.Tz08VpS.SXIRjC12vLFKQ8hGwXAY.8W', 'Administrador', 1),
 ('atencion1',     '$2a$10$w3qUJ0wUp7CS2I9xbsdK5.Tz08VpS.SXIRjC12vLFKQ8hGwXAY.8W', 'Atención al Cliente', 1),
 ('operativo1',    '$2a$10$w3qUJ0wUp7CS2I9xbsdK5.Tz08VpS.SXIRjC12vLFKQ8hGwXAY.8W', 'Área Operativa', 1),
 ('contabilidad1', '$2a$10$w3qUJ0wUp7CS2I9xbsdK5.Tz08VpS.SXIRjC12vLFKQ8hGwXAY.8W', 'Contabilidad y Finanzas', 1),
 ('1012345678',    '$2a$10$fRC5H2osSO8I0bDqYJj/LuTkQ161yZdedz.L.c0.V8IOVu9E6loPy', 'Domiciliario', 1),
 ('1098765432',    '$2a$10$d.uA.FO1.wT0hyRBXkX6a.ZGHvzG5DcPpKNOVPq73gNtzDcqN4GRm', 'Domiciliario', 1);

INSERT INTO domiciliario (id_usuario, documento, nombres, telefono, tipo_vehiculo, placa, estado, fecha_registro) VALUES
 (5, '1012345678', 'Domiciliario 1', '3001112233', 'Moto', 'XYZ45F', 'Disponible', NOW()),
 (6, '1098765432', 'Domiciliario 2', '3015556677', 'Bicicleta', NULL, 'Disponible', NOW());

INSERT INTO producto (nombre, precio_kg, stock_actual_kg, stock_minimo_kg, fecha_ultimo_mov, activo) VALUES
 ('Pollo entero', 12800.00, 42.30, 15.00, NOW(), 1),
 ('Pechuga', 16500.00, 18.40, 10.00, NOW(), 1),
 ('Pierna pernil', 13900.00, 21.50, 12.00, NOW(), 1),
 ('Alas', 11800.00, 9.20, 8.00, NOW(), 1),
 ('Menudencias', 6900.00, 4.00, 3.00, NOW(), 1);

INSERT INTO cliente (nombre, tipo_persona, telefono, direccion) VALUES
 ('Cliente C-0045', 'Natural', '3104424521', 'Calle 45 # 12-30 apto 302'),
 ('Cliente C-0112', 'Natural', '3157781290', 'Carrera 24 # 63-15'),
 ('Restaurante de barrio', 'Jurídica', '6012345678', 'Calle 53 # 20-11');

INSERT INTO proveedor (nit, razon_social) VALUES
 ('900123456-1', 'Proveedor A'),
 ('901654321-7', 'Proveedor B');

INSERT INTO orden_compra (id_proveedor, valor_total, estado) VALUES
 (1, 1284000.00, 'Aprobada'),
 (2, 642500.00, 'Generada');

INSERT INTO ubicacion_almacen (nombre, activa) VALUES ('Nevera 1', 1), ('Nevera 2', 1);

-- Módulo 04: precio vigente inicial de cada producto (historial de precios)
INSERT INTO precio_producto (id_producto, id_usuario, precio_kg, costo_ref_kg, margen_pct, fecha_inicio, fecha_fin, fecha_registro, estado)
SELECT id_producto, 1, precio_kg, NULL, NULL, '2026-11-01', NULL, '2026-11-01 06:00:00', 'Vigente' FROM producto;

-- Módulo 05: categorías de gasto
INSERT INTO categoria_gasto (nombre, activa) VALUES
 ('Arriendo', 1), ('Servicios públicos', 1), ('Nómina', 1), ('Transporte', 1), ('Empaques e insumos', 1), ('Mantenimiento', 1), ('Otros', 1);
