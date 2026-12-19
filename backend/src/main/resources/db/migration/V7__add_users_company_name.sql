-- Nombre comercial obligatorio para cuentas COMPANY (y prohibido para TRAVELER).
ALTER TABLE users ADD COLUMN company_name VARCHAR(150);

-- Backfill de cuentas COMPANY existentes para poder aplicar la restricción.
UPDATE users
SET company_name = concat_ws(' ', first_name, last_name, second_last_name)
WHERE role = 'COMPANY' AND company_name IS NULL;

ALTER TABLE users ADD CONSTRAINT ck_users_company_name_by_role CHECK (
    (role = 'COMPANY' AND company_name IS NOT NULL AND btrim(company_name) <> '')
    OR (role <> 'COMPANY' AND company_name IS NULL)
);
