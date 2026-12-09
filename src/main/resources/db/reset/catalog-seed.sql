-- =========================================================================
-- Données de référence du module CATALOGUE, restaurées par « Réinitialiser » (ResetService).
-- Extrait de docs/bdd/izy/Init.sql : à tenir synchronisé avec ce script.
-- Écarts volontaires avec Init.sql :
--   * type « Chambre A vue » écrit « Chambre à vue » (nom référencé plus bas par le script) ;
--   * l'unité « Unité » est retrouvée par préfixe (« Unit% ») car certaines bases la stockent « Unit‚ » ;
--   * les UPDATE d'additional_service se font par nom et non par id_service en dur ;
--   * meeting_room.created_at est obligatoire et sans valeur par défaut dans le schéma actuel ;
--   * les tarifs de piscine « Teste ... » et le tarif orphelin du plat n°8 ne sont pas recréés.
-- Les tables sont vidées avec RESTART IDENTITY juste avant : les id repartent de 1.
-- =========================================================================


INSERT INTO room_category (name) VALUES ('Chambre'), ('Bungalow');

INSERT INTO room_type (category_id, name, description, is_air_conditioned, default_capacity) VALUES
((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre double',
 'Chambre équipée d''un grand lit, une table avec une chaise, TV Canal+, WiFi, salle d''eau intérieur, eau chaude.',
 FALSE, 2),

((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre à vue',
 'Chambre équipée d''un grand lit, une table avec une chaise, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, et avec une magnifique vue sur le balcon.',
 FALSE, 2),

((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre Twins',
 'Chambre équipée de deux petits lits séparés, une table avec une chaise, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, et avec une magnifique vue sur le balcon.',
 FALSE, 2),

((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre double climatisée',
 'Chambre climatisée équipée d''un grand lit, une table avec une chaise, une penderie avec coffre, TV Canal+, WiFi, salle d''eau intérieur, eau chaude.',
 TRUE, 2),

((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre double climatisée spacieuse',
 'Chambre climatisée équipée d''un grand lit, une table avec une chaise, une penderie avec coffre, un salon de détente, TV Canal+, WiFi, salle d''eau intérieur, eau chaude.',
 TRUE, 2),

((SELECT id_category FROM room_category WHERE name = 'Chambre'),
 'Chambre familiale climatisée',
 'Chambre climatisée équipée d''un grand lit, un petit lit, une table avec une chaise, une armoire, TV Canal+, WiFi, salle d''eau intérieur, eau chaude.',
 TRUE, 3),

((SELECT id_category FROM room_category WHERE name = 'Bungalow'),
 'Bungalow double',
 'Chambre équipée d''un grand lit, une table avec une chaise, une penderie avec coffre, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, un bungalow confortable avec un petit balcon privé.',
 FALSE, 2),

((SELECT id_category FROM room_category WHERE name = 'Bungalow'),
 'Bungalow double climatisée',
 'Chambre climatisée équipée d''un grand lit, une table avec une chaise, une penderie avec coffre, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, un bungalow confortable avec un petit balcon privé.',
 TRUE, 2),

((SELECT id_category FROM room_category WHERE name = 'Bungalow'),
 'Bungalow familial',
 'Deux chambres équipées de deux grands lits, une table avec une chaise, une penderie avec coffre, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, un bungalow confortable avec un petit balcon privé.',
 FALSE, 4),

((SELECT id_category FROM room_category WHERE name = 'Bungalow'),
 'Bungalow familial climatisée',
 'Deux chambres climatisées équipées de deux grands lits, une table avec une chaise, une penderie avec coffre, TV Canal+, WiFi, salle d''eau intérieur, eau chaude, un bungalow confortable avec un petit balcon privé.',
 TRUE, 4);

INSERT INTO equipment (name) VALUES
('Grand lit'), ('Petit lit'), ('Table'), ('Chaise'), ('TV Canal+'), ('WiFi'),
('Salle d''eau intérieure'), ('Eau chaude'), ('Climatisation'),
('Penderie avec coffre'), ('Armoire'), ('Salon de détente'),
('Balcon privé'), ('Balcon avec vue');

INSERT INTO room_type_equipment (type_id, equipment_id, quantity) VALUES
-- Chambre double
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),

-- Chambre à vue
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon avec vue'), 1),

-- Chambre Twins
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Petit lit'), 2),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon avec vue'), 1),

-- Chambre double climatisée
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Climatisation'), 1),

-- Chambre double climatisée spacieuse
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Salon de détente'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_equipment FROM equipment WHERE name = 'Climatisation'), 1),

-- Chambre familiale climatisée
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Petit lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Armoire'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Climatisation'), 1),

-- Bungalow double
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon privé'), 1),

-- Bungalow double climatisée
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon privé'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Climatisation'), 1),

-- Bungalow familial (2 grands lits)
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 2),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon privé'), 1),

-- Bungalow familial climatisée (2 grands lits)
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Grand lit'), 2),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Table'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Chaise'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Penderie avec coffre'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'TV Canal+'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'WiFi'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Salle d''eau intérieure'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Eau chaude'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Balcon privé'), 1),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_equipment FROM equipment WHERE name = 'Climatisation'), 1);

-- Tarifs (par nuit) : une seule ligne active par type aujourd'hui, mais la
-- structure (valid_from/valid_to) permet d'ajouter un futur tarif sans
-- perdre l'historique de ce qui a été facturé aux anciennes réservations.
INSERT INTO room_rate (type_id, unit_id, amount) VALUES
((SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 40000),
((SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 60000),
((SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 60000),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 70000),
((SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 80000),
((SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 100000),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 80000),
((SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 90000),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 120000),
((SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_unit FROM unit WHERE name = 'Nuit'), 130000);

-- Chambres réelles (statut par défaut : Disponible)
INSERT INTO room (ref_room, zone, floor, type_id, status_id) VALUES
('101', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée spacieuse'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('102', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre familiale climatisée'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('103', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('104', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('105', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('106', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('107', 'Bâtiment principal', 1, (SELECT id_type FROM room_type WHERE name = 'Chambre double climatisée'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('202', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('203', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('204', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('205', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('206', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('207', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('208', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre Twins'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('209', 'Bâtiment principal', 2, (SELECT id_type FROM room_type WHERE name = 'Chambre à vue'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B1', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow familial'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B2', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B3', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B4', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow double'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B5', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow double climatisée'), (SELECT id_status FROM room_status WHERE name = 'Disponible')),
('B6', 'Bungalows', NULL, (SELECT id_type FROM room_type WHERE name = 'Bungalow familial climatisée'), (SELECT id_status FROM room_status WHERE name = 'Disponible'));


INSERT INTO additional_service (name, price, scope_id, unit_id, is_deposit) VALUES
-- Chambre
('Supplément matelas sans couverture', 12000, (SELECT id_scope FROM service_scope WHERE code = 'ROOM'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Supplément matelas avec couverture', 20000, (SELECT id_scope FROM service_scope WHERE code = 'ROOM'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),

-- Espace
('SONO', 200000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Droit de ménage', 50000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Droit de sono', 100000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Caution', 100000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), TRUE),
('Droit de boisson si vente', 50000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Droit de traiteur', 100000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE),
('Congélateur', 50000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE),
('Réfrigérateur', 50000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE),
('Marmite', 20000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE),
('Chauffe-plat', 25000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE),
('Carafe', 2000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE),
('Bar à jus', 12000, (SELECT id_scope FROM service_scope WHERE code = 'SPACE'), (SELECT id_unit FROM unit WHERE name LIKE 'Unit%' ORDER BY id_unit LIMIT 1), FALSE);


UPDATE additional_service
SET catering_condition = 'WITHOUT_CATERER'
WHERE name IN ('Congélateur', 'Réfrigérateur', 'Bar à jus');

UPDATE additional_service
SET free_with_caterer = TRUE
WHERE scope_id = (SELECT id_scope FROM service_scope WHERE code = 'SPACE')
    AND name IN ('Congélateur', 'Réfrigérateur', 'Marmite', 'Chauffe-plat', 'Carafe');

INSERT INTO pool (name) VALUES ('Piscine');

INSERT INTO pool_service (code, name) VALUES
('ENTRY', 'Entrée'),
('PRIVATE', 'Privatisation'),
('POOL_RESTAURANT', 'Piscine + Restaurant');

-- Seule la privatisation est exclusive (le service refuse une formule dont is_exclusive ne correspond pas).
UPDATE pool_service SET is_exclusive = TRUE WHERE code = 'PRIVATE';

-- "- 8 ans" = moins de 8 ans (0-7) ; "+ 8 ans" = 8 ans et plus
INSERT INTO pool_rate (service_id, unit_id, meal_included, min_age, max_age, amount) VALUES
((SELECT id_service FROM pool_service WHERE code = 'ENTRY'), (SELECT id_unit FROM unit WHERE name = 'Par personne'), NULL, 0, 7, 3000),
((SELECT id_service FROM pool_service WHERE code = 'ENTRY'), (SELECT id_unit FROM unit WHERE name = 'Par personne'), NULL, 8, NULL, 5000),
((SELECT id_service FROM pool_service WHERE code = 'PRIVATE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), TRUE, NULL, NULL, 150000),
((SELECT id_service FROM pool_service WHERE code = 'PRIVATE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE, NULL, NULL, 120000),
((SELECT id_service FROM pool_service WHERE code = 'POOL_RESTAURANT'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), TRUE, NULL, NULL, 500000),
((SELECT id_service FROM pool_service WHERE code = 'POOL_RESTAURANT'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), FALSE, NULL, NULL, 200000);

INSERT INTO meeting_room (name, created_at) VALUES ('Salle de réunion', CURRENT_TIMESTAMP);

INSERT INTO meeting_room_service (code, name) VALUES
('SIMPLE', 'Simple'),
('SOUND_AND_PROJECTOR', 'Avec sono et projecteur'),
('EVENT', 'Pour un événement');

INSERT INTO meeting_room_rate (meeting_room_id, service_id, unit_id, amount) VALUES
((SELECT id_meeting_room FROM meeting_room WHERE name = 'Salle de réunion'), (SELECT id_service FROM meeting_room_service WHERE code = 'SIMPLE'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), 120000),
((SELECT id_meeting_room FROM meeting_room WHERE name = 'Salle de réunion'), (SELECT id_service FROM meeting_room_service WHERE code = 'SOUND_AND_PROJECTOR'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), 150000),
((SELECT id_meeting_room FROM meeting_room WHERE name = 'Salle de réunion'), (SELECT id_service FROM meeting_room_service WHERE code = 'EVENT'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), 200000);

INSERT INTO space (name, capacity) VALUES ('Grande Salle', 300);

INSERT INTO space_rate (space_id, unit_id, min_persons, max_persons, amount) VALUES
((SELECT id_space FROM space WHERE name = 'Grande Salle'), (SELECT id_unit FROM unit WHERE name = 'Forfait'), 1, 150, 1500000),
((SELECT id_space FROM space WHERE name = 'Grande Salle'), (SELECT id_unit FROM unit WHERE name = 'Par personne'), 151, NULL, 10000);

INSERT INTO space_event (name) VALUES
('Mariage'), ('Anniversaire'), ('Séminaire'), ('Banquet'), ('Conférence'), ('Autre');

INSERT INTO banquet_menu_type (code, name) VALUES
    ('SERVED', 'Plat Servi'),
    ('BUFFET', 'Buffet');

INSERT INTO banquet_rate (menu_type_id, min_persons, max_persons, amount) VALUES
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'SERVED'), 1,   99,  27000),
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'SERVED'), 100, 200, 25000),
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'SERVED'), 201, NULL, 23000),
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'BUFFET'), 1,   99,  55000),
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'BUFFET'), 100, 200, 50000),
    ((SELECT id_menu_type FROM banquet_menu_type WHERE code = 'BUFFET'), 201, NULL, 45000);


INSERT INTO additional_service (name, price, scope_id, unit_id) VALUES
    ('Gâteau',
        3500,
        (SELECT id_scope FROM service_scope WHERE code = 'BANQUET'),
        (SELECT id_unit FROM unit WHERE name = 'Portion')
    ),
    ('Cocktail de Bienvenue',
        7000,
        (SELECT id_scope FROM service_scope WHERE code = 'BANQUET'),
        (SELECT id_unit FROM unit WHERE name = 'Par personne')
        ),
    ('Pause-café',
        7000,
        (SELECT id_scope FROM service_scope WHERE code = 'BANQUET'),
        (SELECT id_unit FROM unit WHERE name = 'Forfait')
        );

INSERT INTO menu_category (name, position) VALUES
('Entrées', 1),
('Plats principaux', 2),
('Desserts', 3),
('Boissons', 4);

INSERT INTO menu_item (category_id,name,code,description) VALUES

-- Entrées (category_id = 1)
(1, 'Salade composée', 'ENT-SALADE-COMPOSE','Salade fraîche composée de légumes'),
(1, 'Soupe du jour', 'ENT-SOUPE-JOUR','Soupe préparée selon les ingrédients disponibles'),

-- Plats principaux (category_id = 2)
(2, 'Poulet rôti', 'PLAT-POULET-ROTI','Poulet rôti accompagné de riz'),
(2, 'Steak de zébu', 'PLAT-STEAK','Steak de zébu accompagné de légumes'),

-- Desserts (category_id = 3)
(3, 'Salade de fruits', 'DES-SALADE-FRUITS','Mélange de fruits frais'),

-- Boissons (category_id = 4)
(4, 'Eau minérale', 'BOI-EAU_MINERALE','Bouteille de 1,5 litre'),
(4, 'CocaCola GM', 'BOI-COCA-GM','Bouteille de 1,5 litre de Coca');


INSERT INTO menu_item_rate (menu_item_id, amount, valid_from, valid_to) VALUES
-- Salade composée : tarif actuel
(1, 12000.00, '2026-01-01', NULL),
-- Soupe du jour : tarif actuel
(2, 8000.00, '2026-01-01', NULL),
-- Poulet rôti : ancien tarif
(3, 25000.00, '2025-01-01', '2025-12-31'),
-- Poulet rôti : nouveau tarif
(3, 30000.00, '2026-01-01', NULL),
-- Steak de zébu : tarif actuel
(4, 35000.00, '2026-01-01', NULL),
-- Salade de fruits : tarif actuel
(5, 10000.00, '2026-01-01', NULL),
-- Eau minérale : tarif actuel
(6, 5000.00, '2026-01-01', NULL),
-- Coca Cola : tarif actuel
(7, 5000.00, '2026-01-01', NULL);
