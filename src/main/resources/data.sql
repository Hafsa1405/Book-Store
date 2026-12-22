INSERT INTO users (name, email, password, role, created_at)
VALUES (
    'Admin',
    'admin@bookstore.com',
--    Admin@123
    '$2a$10$W8Q58zaiokCVuoTLqQvDKer26BU31sLEUZkkMcO0W//8Ddz7fAYxG',
    'ADMIN',
    CURRENT_TIMESTAMP
);