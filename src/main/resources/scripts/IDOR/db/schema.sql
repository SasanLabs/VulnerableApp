DROP TABLE IF EXISTS idor_users;

-- type tells which levels a user belongs to: ID users to levels 1 to 5 and UUID users, the only
-- ones with a uuid, to levels 6 to 10. Levels 1 to 5 only read their users, so they share them and
-- the ID users have no level. Levels 6 to 10 each have their own copy of the UUID users, named by
-- level, so an update in one level never shows up in another one and every level can give its
-- users a different kind of UUID. Every query filters on type or level, so a level only ever reads
-- or updates its own users.
CREATE TABLE idor_users (
    id INT NOT NULL,
    uuid VARCHAR(36),
    username VARCHAR(50),
    password VARCHAR(500),
    salary INT, 
    role VARCHAR(20),
    type VARCHAR(10),
    level VARCHAR(50),
    CONSTRAINT UK_IDOR_USERS_ID_LEVEL UNIQUE (id, level)
);

GRANT SELECT, UPDATE ON idor_users TO application;
