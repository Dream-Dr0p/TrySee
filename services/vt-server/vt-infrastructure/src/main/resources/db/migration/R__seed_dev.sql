-- ═══════════════════════════════════════════════════════════════
-- 开发环境种子数据（可重复执行，Flyway 每次迁移都会重跑）
-- 生产环境不加载：通过 spring.flyway.locations 或 profile 控制。
--
-- 口令：
--   superadmin / admin123     （SUPER_ADMIN）
--   reviewer   / review123    （REVIEWER）
-- ═══════════════════════════════════════════════════════════════

INSERT INTO admin_role (code, name, permissions)
VALUES ('SUPER_ADMIN', '超级管理员', 'admin:*,review:approve,review:first'),
       ('REVIEWER', '审核员', 'review:approve')
ON DUPLICATE KEY UPDATE name = VALUES(name), permissions = VALUES(permissions);

INSERT INTO admin_user (public_id, username, password_hash, status, token_version)
VALUES ('01JADM00000000000000000001', 'superadmin',
        '$2b$10$IdFGE9u.gZ55EDA8C8Eo7umEskBFj18sLCvE3KPG5z8veXbGR10sK', 'ACTIVE', 1),
       ('01JADM00000000000000000002', 'reviewer',
        '$2b$10$4qSWl1KB1VAR/obaI2eFZODbj37hRCD6SDDBbtM7ac0Imbqa2I32G', 'ACTIVE', 1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), status = VALUES(status);

INSERT IGNORE INTO admin_user_role (admin_user_id, admin_role_id)
SELECT u.id, r.id
FROM admin_user u
         JOIN admin_role r ON r.code = 'SUPER_ADMIN'
WHERE u.username = 'superadmin';

INSERT IGNORE INTO admin_user_role (admin_user_id, admin_role_id)
SELECT u.id, r.id
FROM admin_user u
         JOIN admin_role r ON r.code = 'REVIEWER'
WHERE u.username = 'reviewer';

INSERT INTO interest_tag (public_id, code, name_zh, name_en, sort, enabled)
VALUES ('01JTAG00000000000000000001', 'travel', '旅行', 'Travel', 10, 1),
       ('01JTAG00000000000000000002', 'photography', '摄影', 'Photography', 20, 1),
       ('01JTAG00000000000000000003', 'coffee', '咖啡', 'Coffee', 30, 1),
       ('01JTAG00000000000000000004', 'hiking', '徒步', 'Hiking', 40, 1),
       ('01JTAG00000000000000000005', 'movie', '电影', 'Movie', 50, 1),
       ('01JTAG00000000000000000006', 'music', '音乐', 'Music', 60, 1),
       ('01JTAG00000000000000000007', 'reading', '阅读', 'Reading', 70, 1),
       ('01JTAG00000000000000000008', 'food', '美食', 'Food', 80, 1),
       ('01JTAG00000000000000000009', 'fitness', '健身', 'Fitness', 90, 1),
       ('01JTAG00000000000000000010', 'gaming', '游戏', 'Gaming', 100, 1),
       ('01JTAG00000000000000000011', 'craft', '手作', 'Craft', 110, 1),
       ('01JTAG00000000000000000012', 'pet', '宠物', 'Pets', 120, 1),
       ('01JTAG00000000000000000013', 'camping', '露营', 'Camping', 130, 1),
       ('01JTAG00000000000000000014', 'diving', '潜水', 'Diving', 140, 1),
       ('01JTAG00000000000000000015', 'skiing', '滑雪', 'Skiing', 150, 1),
       ('01JTAG00000000000000000016', 'exhibition', '展览', 'Exhibition', 160, 1),
       ('01JTAG00000000000000000017', 'theater', '戏剧', 'Theater', 170, 1),
       ('01JTAG00000000000000000018', 'cycling', '骑行', 'Cycling', 180, 1),
       ('01JTAG00000000000000000019', 'citywalk', '城市漫步', 'City Walk', 190, 1),
       ('01JTAG00000000000000000020', 'cooking', '烹饪', 'Cooking', 200, 1),
       ('01JTAG00000000000000000021', 'boardgame', '桌游', 'Board Game', 210, 1),
       ('01JTAG00000000000000000022', 'yoga', '瑜伽', 'Yoga', 220, 1),
       ('01JTAG00000000000000000023', 'wine', '品酒', 'Wine', 230, 1),
       ('01JTAG00000000000000000024', 'baking', '烘焙', 'Baking', 240, 1),
       ('01JTAG00000000000000000025', 'surfing', '冲浪', 'Surfing', 250, 1),
       ('01JTAG00000000000000000026', 'museum', '博物馆', 'Museum', 260, 1),
       ('01JTAG00000000000000000027', 'concert', '演唱会', 'Concert', 270, 1),
       ('01JTAG00000000000000000028', 'volunteer', '公益', 'Volunteer', 280, 1),
       ('01JTAG00000000000000000029', 'gardening', '园艺', 'Gardening', 290, 1),
       ('01JTAG00000000000000000030', 'writing', '写作', 'Writing', 300, 1)
ON DUPLICATE KEY UPDATE name_zh = VALUES(name_zh), name_en = VALUES(name_en), sort = VALUES(sort);
