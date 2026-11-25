# Fixtures de notificaciones

`generic/` contiene notificaciones **sintéticas** (escritas a mano, no copiadas de ningún banco) para probar el
lector genérico. No representan el formato real de ningún banco.

TODO(pregunta-abierta): agregar una carpeta por banco (`bancolombia/`, `nequi/`, ...) con notificaciones **reales
anonimizadas** (sin nombres ni últimos dígitos reales) y el `package` real, y crear sus plantillas en
`src/main/assets/bank_templates.json`.

Formato: `{ "package", "title", "text", "expected": { "isPurchase", "amountCents", "merchant", "currency"? } }`.
