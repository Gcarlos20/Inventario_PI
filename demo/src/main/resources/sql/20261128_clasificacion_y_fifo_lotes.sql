-- Ejecutar una vez en el editor SQL de Supabase antes de usar esta versión.
BEGIN;

ALTER TABLE public."PRODUCTOS"
    ADD COLUMN IF NOT EXISTS "Tipo_Permanencia" text NOT NULL DEFAULT 'Imperecedero';

UPDATE public."PRODUCTOS" p
SET "Tipo_Permanencia" = 'Perecedero'
WHERE EXISTS (
    SELECT 1
    FROM public."LOTE" l
    WHERE l."Id_producto" = p."Id_Producto"
      AND l."Fecha_Vencimiento" IS NOT NULL
);

ALTER TABLE public."LOTE" ALTER COLUMN "Id_Detalle" DROP NOT NULL;

INSERT INTO public."LOTE" (
    "Fechas_Ingreso", "Fecha_Vencimiento", "Cantidad_Inicial", "Cantidad_Actual",
    "Estado", "Total", "Id_producto", "Id_Detalle"
)
SELECT CURRENT_DATE, NULL, faltante, faltante, 'Activo',
       p."Precio" * faltante, p."Id_Producto", NULL
FROM (
    SELECT producto."Id_Producto", producto."Precio",
           producto."Stock_Inventario" - COALESCE(SUM(lote."Cantidad_Actual"), 0) AS faltante
    FROM public."PRODUCTOS" producto
    LEFT JOIN public."LOTE" lote ON lote."Id_producto" = producto."Id_Producto"
    GROUP BY producto."Id_Producto", producto."Precio", producto."Stock_Inventario"
) p
WHERE faltante > 0;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'PRODUCTOS_Tipo_Permanencia_check'
          AND conrelid = 'public."PRODUCTOS"'::regclass
    ) THEN
        ALTER TABLE public."PRODUCTOS"
            ADD CONSTRAINT "PRODUCTOS_Tipo_Permanencia_check"
            CHECK ("Tipo_Permanencia" IN ('Perecedero', 'Imperecedero'));
    END IF;
END;
$$;

ALTER TABLE public."MOVIMIENTOS"
    ADD COLUMN IF NOT EXISTS "Id_Lote" integer;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'MOVIMIENTOS_Id_Lote_fkey'
          AND conrelid = 'public."MOVIMIENTOS"'::regclass
    ) THEN
        ALTER TABLE public."MOVIMIENTOS"
            ADD CONSTRAINT "MOVIMIENTOS_Id_Lote_fkey"
            FOREIGN KEY ("Id_Lote") REFERENCES public."LOTE" ("Id_Lote") ON DELETE SET NULL;
    END IF;
END;
$$;

DROP PROCEDURE IF EXISTS public.insertar_producto(text, double precision, integer, text, text, integer);
CREATE PROCEDURE public.insertar_producto(
    IN p_codigo text,
    IN p_precio double precision,
    IN p_stock_inventario integer,
    IN p_descripcion text,
    IN p_estado text,
    IN p_stock_minimo integer,
    IN p_tipo_permanencia text,
    OUT p_id_producto integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_stock_inventario <> 0 THEN
        RAISE EXCEPTION 'El stock inicial debe ser cero; registre las existencias mediante una compra.';
    END IF;

    INSERT INTO public."PRODUCTOS" (
        "Codigo", "Precio", "Stock_Inventario", "Descripcion", "Estado",
        "Stock_Minimo", "Tipo_Permanencia"
    ) VALUES (
        p_codigo, p_precio, p_stock_inventario, p_descripcion,
        CASE
            WHEN p_stock_inventario <= 0 THEN 'Agotado'
            WHEN p_stock_inventario <= p_stock_minimo THEN 'Poco stock'
            ELSE 'Disponible'
        END,
        p_stock_minimo, p_tipo_permanencia
    ) RETURNING "Id_Producto" INTO p_id_producto;
END;
$$;

DROP PROCEDURE IF EXISTS public.actualizar_producto(integer, text, double precision, integer, text, text, integer);
CREATE PROCEDURE public.actualizar_producto(
    IN p_id_producto integer,
    IN p_codigo text,
    IN p_precio double precision,
    IN p_stock_inventario integer,
    IN p_descripcion text,
    IN p_estado text,
    IN p_stock_minimo integer,
    IN p_tipo_permanencia text,
    OUT p_actualizado boolean
)
LANGUAGE plpgsql
AS $$
DECLARE
    filas_actualizadas integer;
BEGIN
    UPDATE public."PRODUCTOS"
    SET "Codigo" = p_codigo,
        "Precio" = p_precio,
        "Descripcion" = p_descripcion,
        "Estado" = CASE
            WHEN p_stock_inventario <= 0 THEN 'Agotado'
            WHEN p_stock_inventario <= p_stock_minimo THEN 'Poco stock'
            ELSE 'Disponible'
        END,
        "Stock_Minimo" = p_stock_minimo,
        "Tipo_Permanencia" = p_tipo_permanencia
    WHERE "Id_Producto" = p_id_producto;

    GET DIAGNOSTICS filas_actualizadas = ROW_COUNT;
    p_actualizado := filas_actualizadas > 0;
END;
$$;

DROP PROCEDURE IF EXISTS public.registrar_baja_merma(
    integer, integer, integer, integer, text, text, integer, integer, integer, text
);
CREATE PROCEDURE public.registrar_baja_merma(
    IN p_id_producto integer,
    IN p_id_lote integer,
    IN p_cantidad integer,
    IN p_id_tipo_movimiento integer,
    IN p_motivo text,
    IN p_observacion text,
    IN p_id_usuario integer,
    IN p_stock_anterior integer,
    IN p_stock_nuevo integer,
    IN p_estado_lote_sin_existencias text
)
LANGUAGE plpgsql
AS $$
DECLARE
    filas_actualizadas integer;
BEGIN
    IF p_cantidad <= 0 OR p_stock_nuevo <> p_stock_anterior - p_cantidad THEN
        RAISE EXCEPTION 'Los datos de cantidad o stock de la baja no son válidos.';
    END IF;

    UPDATE public."PRODUCTOS"
    SET "Stock_Inventario" = p_stock_nuevo,
        "Estado" = CASE
            WHEN p_stock_nuevo <= 0 THEN 'Agotado'
            WHEN p_stock_nuevo <= "Stock_Minimo" THEN 'Poco stock'
            ELSE 'Disponible'
        END
    WHERE "Id_Producto" = p_id_producto
      AND "Stock_Inventario" = p_stock_anterior;

    GET DIAGNOSTICS filas_actualizadas = ROW_COUNT;
    IF filas_actualizadas <> 1 THEN
        RAISE EXCEPTION 'No se pudo actualizar el stock del producto %.', p_id_producto;
    END IF;

    IF p_id_lote > 0 THEN
        IF EXISTS (
            SELECT 1
            FROM public."LOTE" anterior
            JOIN public."LOTE" seleccionado ON seleccionado."Id_Lote" = p_id_lote
            WHERE anterior."Id_producto" = p_id_producto
              AND seleccionado."Estado" = 'Activo'
              AND (seleccionado."Fecha_Vencimiento" IS NULL
                   OR seleccionado."Fecha_Vencimiento" >= CURRENT_DATE)
              AND anterior."Estado" = 'Activo'
              AND anterior."Cantidad_Actual" > 0
              AND (anterior."Fecha_Vencimiento" IS NULL
                   OR anterior."Fecha_Vencimiento" >= CURRENT_DATE)
              AND (anterior."Fechas_Ingreso" < seleccionado."Fechas_Ingreso"
                   OR (anterior."Fechas_Ingreso" = seleccionado."Fechas_Ingreso"
                       AND anterior."Id_Lote" < seleccionado."Id_Lote"))
        ) THEN
            RAISE EXCEPTION 'FIFO: primero debe consumirse el lote activo más antiguo.';
        END IF;

        UPDATE public."LOTE"
        SET "Cantidad_Actual" = "Cantidad_Actual" - p_cantidad,
            "Estado" = CASE
                WHEN "Cantidad_Actual" - p_cantidad = 0 THEN p_estado_lote_sin_existencias
                ELSE "Estado"
            END
        WHERE "Id_Lote" = p_id_lote
          AND "Id_producto" = p_id_producto
          AND "Cantidad_Actual" >= p_cantidad;

        GET DIAGNOSTICS filas_actualizadas = ROW_COUNT;
        IF filas_actualizadas <> 1 THEN
            RAISE EXCEPTION 'No se pudo descontar la cantidad del lote.';
        END IF;
    END IF;

    INSERT INTO public."MOVIMIENTOS" (
        "Tipo_Movimiento", "Cantidad", "Stock_Anterior", "Stock_Nuevo",
        "Motivo", "Fecha_Movimiento", "Observacion", "Id_Tipo_Movimiento",
        "Id_Producto", "Id_Usuario", "Id_Lote"
    ) VALUES (
        'Salida', p_cantidad, p_stock_anterior, p_stock_nuevo,
        p_motivo, CURRENT_TIMESTAMP, p_observacion, p_id_tipo_movimiento,
        p_id_producto, p_id_usuario, NULLIF(p_id_lote, 0)
    );
END;
$$;

COMMIT;
