-- El registro asigna el plan 1 a todo usuario nuevo; ninguna migración lo
-- creaba, así que en una base de datos nueva el registro fallaba siempre.
-- INSERT IGNORE: las bases que ya lo tienen (creado a mano) no se tocan.
INSERT IGNORE INTO plans (id, name, description, price, benefits, screen_limit)
VALUES (1, 'Free', 'Plan por defecto', 0, 'Acceso básico', 1);
