-- Solo para el perfil mysql (ver application-mysql.properties).
-- En MySQL "TEXT" admite 64 KB; las imagenes en base64 que sube el frontend lo superan
-- ("Data too long for column"), asi que se amplian a LONGTEXT. Es idempotente.
ALTER TABLE publications MODIFY COLUMN image LONGTEXT NOT NULL;
ALTER TABLE users MODIFY COLUMN proofing_entrepreneure LONGTEXT NULL;
