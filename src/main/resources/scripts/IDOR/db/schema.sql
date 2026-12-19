DROP TABLE IF EXISTS idor_users;

-- type tells which levels a user belongs to: ID users to levels 1 to 5 and UUID users, the only
-- ones with a uuid, to levels 6 to 8. Level 7 still references its users by their numeric id.
-- Every query filters on type, so a level can never read or update the users of the other group.
CREATE TABLE idor_users (
    id INT PRIMARY KEY,
    uuid VARCHAR(36),
    username VARCHAR(50),
    password VARCHAR(500),
    salary INT, 
    role VARCHAR(20),
    type VARCHAR(10)
);

GRANT SELECT, UPDATE ON idor_users TO application;
