-- Le prénom d'un client devient facultatif (réservation d'un nouveau client sans prénom).
ALTER TABLE customer ALTER COLUMN firstname DROP NOT NULL;
