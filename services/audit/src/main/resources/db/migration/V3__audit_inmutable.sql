-- AUD-RF-05: registros de auditoría inmutables a nivel DB.
-- El trigger rechaza cualquier UPDATE o DELETE en audit.acceso,
-- garantizando que un acceso registrado no pueda ser alterado ni eliminado.
CREATE OR REPLACE FUNCTION audit.fn_acceso_inmutable()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Los registros de auditoría son inmutables (AUD-RF-05)';
END;
$$;

CREATE TRIGGER tg_acceso_inmutable
BEFORE UPDATE OR DELETE ON audit.acceso
FOR EACH ROW EXECUTE FUNCTION audit.fn_acceso_inmutable();
