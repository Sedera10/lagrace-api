-- Permission dédiée à la gestion des utilisateurs (création, modification, suppression).
INSERT INTO permission (code, module_code, label, display_order)
VALUES ('USER_MANAGE', 'ACCESS', 'Créer, modifier et supprimer les utilisateurs', 30)
ON CONFLICT (code) DO NOTHING;

-- Accordée par défaut aux rôles qui administrent déjà les accès (ACCESS_MANAGE),
-- pour qu'au moins un administrateur puisse continuer à créer des comptes.
INSERT INTO role_permission (role_id, permission_code, is_active)
SELECT role_id, 'USER_MANAGE', TRUE
FROM role_permission
WHERE permission_code = 'ACCESS_MANAGE' AND is_active
ON CONFLICT (role_id, permission_code) DO NOTHING;
