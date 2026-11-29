-- Formulaire de contact du site vitrine + notifications du back-office.
-- Migration incrémentale pour une base déjà installée (idempotente). Le schéma complet est dans docs/bdd/izy/Schema.sql.

CREATE TABLE contact_message (
    id_contact_message INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id INTEGER REFERENCES customer(id_customer) ON DELETE SET NULL,  -- client connecté, sinon NULL
    full_name   VARCHAR(120) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    phone       VARCHAR(30),
    subject     VARCHAR(20) NOT NULL
        CHECK (subject IN ('RESERVATION','ROOMS','EVENT','POOL','RESTAURANT','COMPLAINT','OTHER')),
    message     TEXT NOT NULL CHECK (char_length(message) BETWEEN 1 AND 5000),
    status      VARCHAR(20) NOT NULL DEFAULT 'NEW'
        CHECK (status IN ('NEW','READ','REPLIED','ARCHIVED')),
    read_at     TIMESTAMPTZ,
    replied_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at  TIMESTAMPTZ                                                    -- suppression logique
);
CREATE INDEX IF NOT EXISTS idx_contact_message_status   ON contact_message (status);
CREATE INDEX IF NOT EXISTS idx_contact_message_created  ON contact_message (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_contact_message_customer ON contact_message (customer_id);
CREATE INDEX IF NOT EXISTS idx_contact_message_email    ON contact_message (email);  -- e-mail déjà stocké en minuscules

-- Notifications du personnel : l'état « lu » est partagé par toute l'équipe.
CREATE TABLE IF NOT EXISTS notification (
    id_notification    INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type               VARCHAR(30) NOT NULL CHECK (type IN ('CONTACT_MESSAGE','WEBSITE_BOOKING')),
    title              VARCHAR(150) NOT NULL,
    body               TEXT NOT NULL,
    contact_message_id INTEGER REFERENCES contact_message(id_contact_message) ON DELETE CASCADE,
    booking_id         INTEGER REFERENCES booking(id_booking) ON DELETE CASCADE,
    read_at            TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK ((type = 'CONTACT_MESSAGE') = (contact_message_id IS NOT NULL)),
    CHECK ((type = 'WEBSITE_BOOKING') = (booking_id IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS idx_notification_created ON notification (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notification_unread  ON notification (created_at DESC) WHERE read_at IS NULL;
