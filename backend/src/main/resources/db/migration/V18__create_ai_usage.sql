-- Qué hace: apunta cada consulta del asistente que gasta IA.
-- Para qué sirve: con estas filas se aplican los límites por persona, por día y por mes. La frase del viajero no se
-- guarda. Si alguien borra su cuenta, su gasto sigue sumando, pero sin dueño.
CREATE TABLE ai_usage (
    id               UUID PRIMARY KEY,
    user_id          UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    -- Vacíos mientras la consulta está en marcha.
    route            VARCHAR(16),
    outcome          VARCHAR(16),
    embedding_tokens INTEGER NOT NULL DEFAULT 0,
    input_tokens     INTEGER NOT NULL DEFAULT 0,
    output_tokens    INTEGER NOT NULL DEFAULT 0,
    -- Estimado con los precios configurados. La factura del proveedor manda.
    cost_usd         NUMERIC(14, 8) NOT NULL
);

CREATE INDEX idx_ai_usage_created_at ON ai_usage (created_at);
CREATE INDEX idx_ai_usage_user_id ON ai_usage (user_id);
