-- Qué es: la regla "no puede haber dos empresas con el mismo nombre", puesta en la base de datos.
-- Para qué sirve: aunque dos personas registren "Llama" y "llama" en el mismo instante,
--                 PostgreSQL solo deja entrar a la primera. Java solo no puede garantizarlo.

-- Paso 1: dejar los nombres que ya existen igual que los deja User.sanitizeCompanyName en Java.
-- Se lee de dentro hacia fuera:
--   1) quita caracteres invisibles (por ejemplo, el espacio de ancho cero),
--   2) normalize(..., NFKC) unifica letras que se ven igual pero se guardan distinto,
--   3) convierte cualquier grupo de espacios, tabuladores o saltos de línea en un solo espacio,
--   4) btrim quita los espacios de los extremos y lower lo pasa todo a minúsculas.
UPDATE users
SET company_name = lower(btrim(regexp_replace(
        normalize(
            regexp_replace(company_name, '[\u00AD\u200B-\u200F\u202A-\u202E\u2060-\u2064\uFEFF]+', '', 'g'),
            NFKC
        ),
        '\s+', ' ', 'g'
    )))
WHERE company_name IS NOT NULL;

-- Paso 2: prohibir repetidos. Los viajeros tienen company_name = NULL y no chocan entre sí,
-- porque para PostgreSQL dos NULL nunca son iguales.
-- Si ya hubiera dos empresas con el mismo nombre, esta línea falla a propósito y la migración se
-- deshace entera: qué empresa conserva el nombre lo tiene que decidir una persona, no un script.
ALTER TABLE users ADD CONSTRAINT uk_users_company_name UNIQUE (company_name);
