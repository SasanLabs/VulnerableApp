-- ID users. Each of the levels 1 to 5 has its own copy of Alice, Bob and Charlie.
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (1, NULL, 'Alice', 'A1B2C3D4E5F60708:141efd4aa55f37300ad1c06d63854eca83a8d41953c5667b9d24eaff4a3edd1d', 50000, 'USER', 'ID', 'LEVEL_1');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (2, NULL, 'Bob', '6F1A9D3C7B2E4A10:45a030daed4d65abc5a415713850c1b23393b8439b25e6302e402e78bd6e0779', 60000, 'USER', 'ID', 'LEVEL_1');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (3, NULL, 'Charlie', 'C4E8B1D9A2F63750:3e726031f6e72f90016a76ac7522b76b44bbea801b8fbb86e6e51e4c418f4f53', 70000, 'ADMIN', 'ID', 'LEVEL_1');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (4, NULL, 'Alice', 'A1B2C3D4E5F60708:141efd4aa55f37300ad1c06d63854eca83a8d41953c5667b9d24eaff4a3edd1d', 50000, 'USER', 'ID', 'LEVEL_2');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (5, NULL, 'Bob', '6F1A9D3C7B2E4A10:45a030daed4d65abc5a415713850c1b23393b8439b25e6302e402e78bd6e0779', 60000, 'USER', 'ID', 'LEVEL_2');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (6, NULL, 'Charlie', 'C4E8B1D9A2F63750:3e726031f6e72f90016a76ac7522b76b44bbea801b8fbb86e6e51e4c418f4f53', 70000, 'ADMIN', 'ID', 'LEVEL_2');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (7, NULL, 'Alice', 'A1B2C3D4E5F60708:141efd4aa55f37300ad1c06d63854eca83a8d41953c5667b9d24eaff4a3edd1d', 50000, 'USER', 'ID', 'LEVEL_3');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (8, NULL, 'Bob', '6F1A9D3C7B2E4A10:45a030daed4d65abc5a415713850c1b23393b8439b25e6302e402e78bd6e0779', 60000, 'USER', 'ID', 'LEVEL_3');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (9, NULL, 'Charlie', 'C4E8B1D9A2F63750:3e726031f6e72f90016a76ac7522b76b44bbea801b8fbb86e6e51e4c418f4f53', 70000, 'ADMIN', 'ID', 'LEVEL_3');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (10, NULL, 'Alice', 'A1B2C3D4E5F60708:141efd4aa55f37300ad1c06d63854eca83a8d41953c5667b9d24eaff4a3edd1d', 50000, 'USER', 'ID', 'LEVEL_4');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (11, NULL, 'Bob', '6F1A9D3C7B2E4A10:45a030daed4d65abc5a415713850c1b23393b8439b25e6302e402e78bd6e0779', 60000, 'USER', 'ID', 'LEVEL_4');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (12, NULL, 'Charlie', 'C4E8B1D9A2F63750:3e726031f6e72f90016a76ac7522b76b44bbea801b8fbb86e6e51e4c418f4f53', 70000, 'ADMIN', 'ID', 'LEVEL_4');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (13, NULL, 'Alice', 'A1B2C3D4E5F60708:141efd4aa55f37300ad1c06d63854eca83a8d41953c5667b9d24eaff4a3edd1d', 50000, 'USER', 'ID', 'LEVEL_5');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (14, NULL, 'Bob', '6F1A9D3C7B2E4A10:45a030daed4d65abc5a415713850c1b23393b8439b25e6302e402e78bd6e0779', 60000, 'USER', 'ID', 'LEVEL_5');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (15, NULL, 'Charlie', 'C4E8B1D9A2F63750:3e726031f6e72f90016a76ac7522b76b44bbea801b8fbb86e6e51e4c418f4f53', 70000, 'ADMIN', 'ID', 'LEVEL_5');

-- UUID users. Each of the levels 6 to 10 has its own copy of David, Eve and Frank, and only David
-- can log in from the UI. Levels 6 and 7 give them sequential UUIDs that follow their ids, so the
-- UUID of the next user is easy to predict.
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (16, '00000000-0000-0000-0000-000000000016', 'David', '9E4B7D21C6A35F08:2b30beeb9aaaf61e1cc80e571033177adc2dc54d98376437058a2c35f9f50501', 55000, 'USER', 'UUID', 'LEVEL_6');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (17, '00000000-0000-0000-0000-000000000017', 'Eve', '3C8F1A6E2D9B4705:a617865ad4dc9307eb0cb632f1a2ee699b83d6b81da5faa74087cf60f1b7fc18', 80000, 'ADMIN', 'UUID', 'LEVEL_6');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (18, '00000000-0000-0000-0000-000000000018', 'Frank', 'B71D5E2A9F4C6830:c0adc0905e5992d893502d54811b8134aaee5c102cd74d2ab9cb3e6123560874', 65000, 'USER', 'UUID', 'LEVEL_6');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (19, '00000000-0000-0000-0000-000000000019', 'David', '9E4B7D21C6A35F08:2b30beeb9aaaf61e1cc80e571033177adc2dc54d98376437058a2c35f9f50501', 55000, 'USER', 'UUID', 'LEVEL_7');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (20, '00000000-0000-0000-0000-000000000020', 'Eve', '3C8F1A6E2D9B4705:a617865ad4dc9307eb0cb632f1a2ee699b83d6b81da5faa74087cf60f1b7fc18', 80000, 'ADMIN', 'UUID', 'LEVEL_7');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (21, '00000000-0000-0000-0000-000000000021', 'Frank', 'B71D5E2A9F4C6830:c0adc0905e5992d893502d54811b8134aaee5c102cd74d2ab9cb3e6123560874', 65000, 'USER', 'UUID', 'LEVEL_7');

-- Levels 8 to 10 give them random UUIDs, except for Eve, whose UUID is a single repeated digit,
-- a different one in every level.
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (22, '1d860aff-aaee-4069-85d2-db8e8ae30f27', 'David', '9E4B7D21C6A35F08:2b30beeb9aaaf61e1cc80e571033177adc2dc54d98376437058a2c35f9f50501', 55000, 'USER', 'UUID', 'LEVEL_8');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (23, '33333333-3333-3333-3333-333333333333', 'Eve', '3C8F1A6E2D9B4705:a617865ad4dc9307eb0cb632f1a2ee699b83d6b81da5faa74087cf60f1b7fc18', 80000, 'ADMIN', 'UUID', 'LEVEL_8');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (24, '87a14494-204e-42cf-bdb7-37ff91f09972', 'Frank', 'B71D5E2A9F4C6830:c0adc0905e5992d893502d54811b8134aaee5c102cd74d2ab9cb3e6123560874', 65000, 'USER', 'UUID', 'LEVEL_8');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (25, '38b8b275-e78a-41bd-ab82-f2c916cb3601', 'David', '9E4B7D21C6A35F08:2b30beeb9aaaf61e1cc80e571033177adc2dc54d98376437058a2c35f9f50501', 55000, 'USER', 'UUID', 'LEVEL_9');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (26, '44444444-4444-4444-4444-444444444444', 'Eve', '3C8F1A6E2D9B4705:a617865ad4dc9307eb0cb632f1a2ee699b83d6b81da5faa74087cf60f1b7fc18', 80000, 'ADMIN', 'UUID', 'LEVEL_9');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (27, '39331dc0-baa7-4658-8ef2-f251b0277f35', 'Frank', 'B71D5E2A9F4C6830:c0adc0905e5992d893502d54811b8134aaee5c102cd74d2ab9cb3e6123560874', 65000, 'USER', 'UUID', 'LEVEL_9');

INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (28, 'bfcd38bf-2faa-448b-84a0-982c49b9c8cb', 'David', '9E4B7D21C6A35F08:2b30beeb9aaaf61e1cc80e571033177adc2dc54d98376437058a2c35f9f50501', 55000, 'USER', 'UUID', 'LEVEL_10');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (29, '55555555-5555-5555-5555-555555555555', 'Eve', '3C8F1A6E2D9B4705:a617865ad4dc9307eb0cb632f1a2ee699b83d6b81da5faa74087cf60f1b7fc18', 80000, 'ADMIN', 'UUID', 'LEVEL_10');
INSERT INTO idor_users (id, uuid, username, password, salary, role, type, level) VALUES (30, '303006cf-094d-4210-a875-7100c83b1174', 'Frank', 'B71D5E2A9F4C6830:c0adc0905e5992d893502d54811b8134aaee5c102cd74d2ab9cb3e6123560874', 65000, 'USER', 'UUID', 'LEVEL_10');
