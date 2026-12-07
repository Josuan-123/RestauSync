-- Additive migration for the existing PostgreSQL database.
-- The legacy menus, commandes, details_commande and reservations tables are reused.
BEGIN;

CREATE TABLE IF NOT EXISTS clients (
    id_client BIGSERIAL PRIMARY KEY, nom VARCHAR(80) NOT NULL, prenom VARCHAR(80) NOT NULL,
    email VARCHAR(160), telephone VARCHAR(30)
);
-- Mobile login is kept outside the admin-facing client directory columns.
CREATE TABLE IF NOT EXISTS client_accounts (
    id_client BIGINT PRIMARY KEY REFERENCES clients(id_client) ON DELETE CASCADE,
    email_normalized VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS client_sessions (
    token_hash CHAR(64) PRIMARY KEY,
    id_client BIGINT NOT NULL REFERENCES clients(id_client) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_client_sessions_client ON client_sessions (id_client, expires_at DESC);
CREATE TABLE IF NOT EXISTS client_password_resets (
    id_client BIGINT PRIMARY KEY REFERENCES clients(id_client) ON DELETE CASCADE,
    code_hash CHAR(64) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS employes (
    id_employe BIGSERIAL PRIMARY KEY, nom VARCHAR(80) NOT NULL, prenom VARCHAR(80) NOT NULL,
    role VARCHAR(80) NOT NULL, email VARCHAR(160)
);
CREATE TABLE IF NOT EXISTS login (id BIGSERIAL PRIMARY KEY, "Pseudo" VARCHAR(40) NOT NULL, "Password" VARCHAR(255) NOT NULL);
CREATE TABLE IF NOT EXISTS menus (
    id_menu BIGSERIAL PRIMARY KEY, nom VARCHAR(120) NOT NULL, description TEXT,
    prix NUMERIC(10,2) NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS commandes (
    id_commande BIGSERIAL PRIMARY KEY, id_table INTEGER,
    date_commande TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    statut VARCHAR(30) NOT NULL DEFAULT 'OUVERTE'
);
CREATE TABLE IF NOT EXISTS details_commande (
    id_detail BIGSERIAL PRIMARY KEY, id_commande BIGINT REFERENCES commandes(id_commande) ON DELETE CASCADE,
    id_menu BIGINT REFERENCES menus(id_menu) ON DELETE SET NULL, quantite INTEGER NOT NULL DEFAULT 1,
    prix_total NUMERIC(12,2) NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS reservations (
    id_reservation BIGSERIAL PRIMARY KEY, id_client BIGINT REFERENCES clients(id_client) ON DELETE SET NULL,
    id_table BIGINT, date_reservation DATE, heure TIME, nombre_personnes INTEGER, statut VARCHAR(30)
);
CREATE TABLE IF NOT EXISTS tables_restaurant (
    id_table BIGSERIAL PRIMARY KEY, numero_table INTEGER NOT NULL,
    capacite INTEGER NOT NULL DEFAULT 4, etat VARCHAR(30) NOT NULL DEFAULT 'DISPONIBLE'
);

ALTER TABLE login ALTER COLUMN "Password" TYPE VARCHAR(255);
CREATE INDEX IF NOT EXISTS ix_login_pseudo ON login ("Pseudo");

-- Extend existing dishes with presentation and availability data.
ALTER TABLE menus ADD COLUMN IF NOT EXISTS categorie VARCHAR(40) NOT NULL DEFAULT 'Plat';
ALTER TABLE menus ADD COLUMN IF NOT EXISTS image VARCHAR(160) NOT NULL DEFAULT 'alex-haney-CAhjZmVk5H4-unsplash.jpg';
ALTER TABLE menus ADD COLUMN IF NOT EXISTS disponible BOOLEAN NOT NULL DEFAULT TRUE;
CREATE INDEX IF NOT EXISTS ix_menus_category ON menus (categorie, nom);

-- Preserve a customer name and contact snapshot even if the linked client is later removed.
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS client_name VARCHAR(160) NOT NULL DEFAULT 'Client de passage';
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS telephone VARCHAR(30) NOT NULL DEFAULT '';
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS notes VARCHAR(500) NOT NULL DEFAULT '';
UPDATE reservations r SET client_name = trim(concat_ws(' ', c.prenom, c.nom)), telephone = COALESCE(c.telephone, '')
FROM clients c WHERE r.id_client = c.id_client AND r.client_name = 'Client de passage';
UPDATE reservations SET statut = 'EN_ATTENTE' WHERE statut IS NULL OR trim(statut) = '';
UPDATE reservations SET statut = 'CONFIRMEE' WHERE lower(trim(statut)) IN ('confirmée','confirmee','confirmée','confirmed');
UPDATE reservations SET statut = 'ANNULEE' WHERE lower(trim(statut)) IN ('annulée','annulee','annule','cancelled','canceled');
UPDATE reservations SET statut = 'HONOREE' WHERE lower(trim(statut)) IN ('honorée','honoree','honored','honoured','terminée','terminee');
UPDATE reservations SET statut = 'EN_ATTENTE' WHERE lower(trim(statut)) IN ('en attente','pending','à confirmer','a confirmer');
CREATE INDEX IF NOT EXISTS ix_reservations_date_time ON reservations (date_reservation, heure);

UPDATE tables_restaurant SET etat = 'DISPONIBLE'
WHERE etat IS NULL OR lower(trim(etat)) IN ('libre','available','disponible');
UPDATE tables_restaurant SET etat = 'INDISPONIBLE'
WHERE lower(trim(etat)) IN ('unavailable','indisponible','hors service');
UPDATE tables_restaurant SET etat = 'OCCUPEE'
WHERE lower(trim(etat)) IN ('occupée','occupee','occupied','en service');
INSERT INTO tables_restaurant (numero_table, capacite, etat)
SELECT seed.numero_table, seed.capacite, 'DISPONIBLE'
FROM (VALUES (1,2),(2,2),(3,4),(4,4),(5,4),(6,6),(7,6),(8,8)) AS seed(numero_table, capacite)
WHERE NOT EXISTS (SELECT 1 FROM tables_restaurant existing WHERE existing.numero_table = seed.numero_table);

-- Keep the original order IDs/tables while adding ticket and item snapshots.
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS client_name VARCHAR(160) NOT NULL DEFAULT 'Client de passage';
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS total NUMERIC(12,2) NOT NULL DEFAULT 0;
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS customer_phone VARCHAR(30) NOT NULL DEFAULT '';
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS service_type VARCHAR(20) NOT NULL DEFAULT 'SUR_PLACE';
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS tracking_code UUID;
ALTER TABLE commandes ADD COLUMN IF NOT EXISTS id_client BIGINT REFERENCES clients(id_client) ON DELETE SET NULL;
CREATE UNIQUE INDEX IF NOT EXISTS ux_commandes_tracking_code ON commandes (tracking_code) WHERE tracking_code IS NOT NULL;
UPDATE commandes SET statut = 'OUVERTE' WHERE statut IS NULL OR trim(statut) = '';
UPDATE commandes SET statut = 'PAYEE' WHERE lower(trim(statut)) IN ('payée','payee','paid','encaissée','encaissee','terminee','terminée');
UPDATE commandes SET statut = 'ANNULEE' WHERE lower(trim(statut)) IN ('annulée','annulee','annule','cancelled','canceled');
UPDATE commandes SET statut = 'OUVERTE' WHERE lower(trim(statut)) IN ('en attente','en cours','ouverte','open','pending','à préparer','a preparer');
ALTER TABLE details_commande ADD COLUMN IF NOT EXISTS item_name VARCHAR(120) NOT NULL DEFAULT '';
ALTER TABLE details_commande ADD COLUMN IF NOT EXISTS unit_price NUMERIC(10,2) NOT NULL DEFAULT 0;
UPDATE details_commande d SET item_name = COALESCE(m.nom, 'Article du menu'), unit_price = COALESCE(m.prix, 0)
FROM menus m WHERE d.id_menu = m.id_menu AND (d.item_name = '' OR d.unit_price = 0);
UPDATE commandes c SET total = COALESCE((SELECT SUM(d.prix_total) FROM details_commande d WHERE d.id_commande = c.id_commande), 0)
WHERE c.total = 0;
CREATE INDEX IF NOT EXISTS ix_commandes_date ON commandes (date_commande DESC);

ALTER TABLE reservations ADD COLUMN IF NOT EXISTS tracking_code UUID;
CREATE UNIQUE INDEX IF NOT EXISTS ux_reservations_tracking_code ON reservations (tracking_code) WHERE tracking_code IS NOT NULL;

-- Add a small starter menu only when each dish name is absent. Existing dishes are kept.
INSERT INTO menus (nom, categorie, description, prix, image)
SELECT seed.nom, seed.categorie, seed.description, seed.prix, seed.image
FROM (VALUES
    ('Tartare de tomates anciennes', 'Entrée', 'Tomates de saison, basilic frais et huile d’olive.', 850.00, 'alex-haney-CAhjZmVk5H4-unsplash.jpg'),
    ('Velouté du marché', 'Entrée', 'Légumes du jour, crème légère et herbes fraîches.', 650.00, 'jenn-kosar-jrWoDRmhwRY-unsplash.jpg'),
    ('Poulet rôti aux herbes', 'Plat', 'Poulet fermier, pommes grenailles et jus au romarin.', 1450.00, 'pablo-merchan-montes-Orz90t6o0e4-unsplash.jpg'),
    ('Pâtes crémeuses aux champignons', 'Plat', 'Champignons sautés, parmesan et persil.', 1250.00, 'patrick-tomasso-NlcCPeKNmwg-unsplash.jpg'),
    ('Tarte fine aux pommes', 'Dessert', 'Pommes caramélisées et crème vanillée.', 550.00, 'simon-karemann-p85-MG66GRY-unsplash.jpg'),
    ('Fondant au chocolat', 'Dessert', 'Cœur coulant, cacao et une touche de fleur de sel.', 600.00, 'clifford-VobvKmG-StA-unsplash.jpg')
) AS seed(nom, categorie, description, prix, image)
WHERE NOT EXISTS (SELECT 1 FROM menus existing WHERE existing.nom = seed.nom);

COMMIT;
