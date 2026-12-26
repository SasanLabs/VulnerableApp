DROP TABLE IF EXISTS idor_users;

-- Every level has its own copy of its users, named by level, and the ids and UUIDs are unique
-- across all levels. type tells which group of levels a user belongs to: ID users to levels 1 to 5
-- and UUID users, the only ones with a uuid, to levels 6 to 10. A user can only log in to its own
-- level. Levels 1 to 5 only read, and look profiles up among all ID users. Levels 6 to 10 only read
-- or update their own users, so an update in one level never shows up in another one and every
-- level can give its users a different kind of UUID.
CREATE TABLE idor_users (
    id INT PRIMARY KEY,
    uuid VARCHAR(36),
    username VARCHAR(50),
    password VARCHAR(500),
    salary INT, 
    role VARCHAR(20),
    type VARCHAR(10),
    level VARCHAR(50) NOT NULL,
    CONSTRAINT UK_IDOR_USERS_UUID UNIQUE (uuid)
);

GRANT SELECT, UPDATE ON idor_users TO application;
