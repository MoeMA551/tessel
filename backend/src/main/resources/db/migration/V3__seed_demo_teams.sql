-- Made-up demo data. Every account's password is: demo1234
-- Two teams, so you can show that a manager only sees their own team.

INSERT INTO teams (id, name) VALUES
    (1, 'Front Desk'),
    (2, 'Housekeeping');

INSERT INTO users (id, email, password_hash, full_name, role, team_id) VALUES
    (1,  'aiko.tanaka@example.com',  '{bcrypt}$2b$10$EsqRkvY/tbYoXtREc1S6yONsP4aL0xgxGsZbSkN1tSFC2v5YyNVRK', 'Aiko Tanaka',  'MANAGER',  1),
    (2,  'kenji.sato@example.com',   '{bcrypt}$2b$10$YLR1K26AWJz3RCilZ4BzFuoiscqfyVzzUNwr4I7DJJeb8ypNNWVoe', 'Kenji Sato',   'EMPLOYEE', 1),
    (3,  'mia.lopez@example.com',    '{bcrypt}$2b$10$y8T/f.c0/AA8LvFamO.pNuJ2Qkmou6KIauUWNbRwOvg/Ny44Ktf9K', 'Mia Lopez',    'EMPLOYEE', 1),
    (4,  'arjun.mehta@example.com',  '{bcrypt}$2b$10$xh0RVJ.4LZimkL4G46s5WOZUQ9YIjGY528ZVaVW9KwZq1m7p6fQNK', 'Arjun Mehta',  'EMPLOYEE', 1),
    (5,  'sofia.rossi@example.com',  '{bcrypt}$2b$10$PzU18sDk/aOyq6m./7Mv/ubd8S2mSpd/kwBsho/hdEKE6yhahBauG', 'Sofia Rossi',  'EMPLOYEE', 1),
    (6,  'lukas.weber@example.com',  '{bcrypt}$2b$10$xo81tFAerWJ78o8NldxdLuJ9WY109uYFRyrgXs3yfCo0kOfJmk6Lq', 'Lukas Weber',  'EMPLOYEE', 1),
    (7,  'hana.kim@example.com',     '{bcrypt}$2b$10$uecfiJEJMp4jjGQrtMK2Vu1NBJxA2923YByJh20lXa5WMaeh9.Cqu', 'Hana Kim',     'EMPLOYEE', 1),
    (8,  'daniel.okafor@example.com','{bcrypt}$2b$10$K.ZJQ/mZN2CzL5fK5E70ne9HVR6Jipte.JAjwXQLnnP5VekQNWUpy', 'Daniel Okafor','MANAGER',  2),
    (9,  'lena.novak@example.com',   '{bcrypt}$2b$10$IdSoVBjrsXYu8MNA6mH1FeS0l9T1RkOuW0TgW2Jjuv9F7AV5cB7lC', 'Lena Novak',   'EMPLOYEE', 2),
    (10, 'tomas.silva@example.com',  '{bcrypt}$2b$10$jS8JSnnLtSoUm2mdsdn5/uhthwRu3A5vGF/1Ap.2EF08nXhjk0ot2', 'Tomas Silva',  'EMPLOYEE', 2);

UPDATE teams SET manager_id = 1 WHERE id = 1;
UPDATE teams SET manager_id = 8 WHERE id = 2;

-- We set the ids by hand, so move the counters past them
SELECT setval(pg_get_serial_sequence('teams', 'id'), (SELECT max(id) FROM teams));
SELECT setval(pg_get_serial_sequence('users', 'id'), (SELECT max(id) FROM users));
