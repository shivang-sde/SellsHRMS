-- Phase 5.6: grant Remote Desk permissions to administrator roles.
-- remote.view and remote.control are distinct permissions; control never
-- implies consent. Existing role-permission rows are preserved (INSERT IGNORE).
INSERT IGNORE INTO tbl_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM tbl_role r
JOIN tbl_permission p ON p.code IN ('remote.view', 'remote.control')
WHERE r.name IN ('ORG_ADMIN', 'SUPER_ADMIN');
