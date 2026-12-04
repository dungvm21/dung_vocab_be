-- V9: Seed starter public decks + cards from docs/seed/starter-vocabulary.md.
-- Lets a newly registered user study immediately without creating any deck.
--
-- Seeding owner: dedicated system user "quizlet-official" (ROLE_USER, unique
-- username/email). Its password is a BCrypt hash of a random value that was
-- generated at migration-authoring time and then discarded — nobody can log
-- in as it (the users table has no enabled/locked flag; V1 frozen).
-- No hard-coded ids: decks reference the user by username, cards reference
-- decks by (title, creator). Insert order = file order (Deck.cards @OrderBy id ASC).

INSERT INTO users (username, email, password, role, created_at)
VALUES ('quizlet-official', 'quizlet-official@system.local', '$2y$12$bFXqe/cxqwIJJMDjU0E6quRwi6j.FaNy26HMWy4DCQXIz5ACGzcPy', 'ROLE_USER', now());

-- Deck: Lớp 10 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Lớp 10', 'Từ vựng theo các chủ đề thường gặp ở trình độ lớp 10: gia đình, sức khỏe, cộng đồng, môi trường.', 'Học đường', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'household chores', '(n) việc nhà', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'responsibility', '(n) trách nhiệm', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'generation gap', '(n) khoảng cách thế hệ', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'respect', '(v) tôn trọng', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'tradition', '(n) truyền thống', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'nuclear family', '(n) gia đình hạt nhân (cha mẹ và con cái)', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'extended family', '(n) gia đình nhiều thế hệ', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'volunteer', '(n) tình nguyện viên', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'community', '(n) cộng đồng', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'environment', '(n) môi trường', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'pollution', '(n) sự ô nhiễm', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'recycle', '(v) tái chế', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'protect', '(v) bảo vệ', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'workout', '(n) buổi tập thể dục', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'healthy', '(adj) khỏe mạnh, lành mạnh', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'balanced diet', '(n) chế độ ăn cân bằng', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'invention', '(n) phát minh', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'discover', '(v) khám phá, phát hiện', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'experience', '(n) kinh nghiệm, trải nghiệm', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'achievement', '(n) thành tựu', NULL, id FROM decks
WHERE title = 'Lớp 10'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Lớp 11 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Lớp 11', 'Từ vựng theo các chủ đề thường gặp ở trình độ lớp 11: tình bạn, văn hóa, biến đổi khí hậu, giáo dục, xã hội.', 'Học đường', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'friendship', '(n) tình bạn', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'trust', '(v) tin tưởng', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'support', '(v) ủng hộ, hỗ trợ', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'cultural diversity', '(n) sự đa dạng văn hóa', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'custom', '(n) phong tục', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'festival', '(n) lễ hội', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'global warming', '(n) sự nóng lên toàn cầu', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'greenhouse gas', '(n) khí nhà kính', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'climate change', '(n) biến đổi khí hậu', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'renewable energy', '(n) năng lượng tái tạo', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'biodiversity', '(n) đa dạng sinh học', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'endangered', '(adj) có nguy cơ tuyệt chủng', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'conservation', '(n) sự bảo tồn thiên nhiên', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'scholarship', '(n) học bổng', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'vocational', '(adj) thuộc về dạy nghề', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'apply', '(v) nộp đơn, ứng tuyển', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'qualification', '(n) bằng cấp, trình độ chuyên môn', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'inequality', '(n) sự bất bình đẳng', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'poverty', '(n) sự nghèo đói', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'cooperation', '(n) sự hợp tác', NULL, id FROM decks
WHERE title = 'Lớp 11'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Lớp 12 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Lớp 12', 'Từ vựng theo các chủ đề thường gặp ở trình độ lớp 12: đô thị hóa, trí tuệ nhân tạo, nghề nghiệp, học tập suốt đời.', 'Học đường', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'urbanisation', '(n) quá trình đô thị hóa', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'infrastructure', '(n) cơ sở hạ tầng', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'population', '(n) dân số', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'artificial intelligence', '(n) trí tuệ nhân tạo', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'innovation', '(n) sự đổi mới, sáng tạo', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'automation', '(n) sự tự động hóa', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'career', '(n) sự nghiệp', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'profession', '(n) nghề nghiệp đòi hỏi chuyên môn', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'internship', '(n) kỳ thực tập', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'recruitment', '(n) việc tuyển dụng', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'lifelong learning', '(n) học tập suốt đời', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'curriculum', '(n) chương trình học', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'entrance exam', '(n) kỳ thi tuyển sinh', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'undergraduate', '(n) sinh viên đại học chưa tốt nghiệp', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'mental health', '(n) sức khỏe tinh thần', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sustainable', '(adj) bền vững', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'globalisation', '(n) toàn cầu hóa', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'heritage', '(n) di sản', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'preserve', '(v) giữ gìn, bảo tồn', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'consequence', '(n) hậu quả', NULL, id FROM decks
WHERE title = 'Lớp 12'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: TOEIC 600 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'TOEIC 600', 'Từ vựng văn phòng và công việc hằng ngày thường gặp trong TOEIC mức khoảng 600.', 'TOEIC', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'agenda', '(n) chương trình nghị sự', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'deadline', '(n) hạn chót', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'invoice', '(n) hóa đơn', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'receipt', '(n) biên lai', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'supervisor', '(n) người giám sát', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'colleague', '(n) đồng nghiệp', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'candidate', '(n) ứng viên', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'résumé', '(n) sơ yếu lý lịch (CV)', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'appointment', '(n) cuộc hẹn', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'schedule', '(n) lịch trình', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'reservation', '(n) sự đặt chỗ trước', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'refund', '(n) sự hoàn tiền', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'shipment', '(n) lô hàng vận chuyển', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'inventory', '(n) hàng tồn kho', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'supplier', '(n) nhà cung cấp', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'warranty', '(n) bảo hành', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'brochure', '(n) tờ rơi giới thiệu', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'attend', '(v) tham dự', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'approve', '(v) phê duyệt', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'reschedule', '(v) dời lịch', NULL, id FROM decks
WHERE title = 'TOEIC 600'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: TOEIC 700 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'TOEIC 700', 'Từ vựng kinh doanh, tài chính và nhân sự thường gặp trong TOEIC mức khoảng 700.', 'TOEIC', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'negotiate', '(v) đàm phán', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'contract', '(n) hợp đồng', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'budget', '(n) ngân sách', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'revenue', '(n) doanh thu', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'expense', '(n) chi phí', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'profit margin', '(n) biên lợi nhuận', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'quarterly', '(adj) hằng quý', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'subsidiary', '(n) công ty con', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'merger', '(n) sự sáp nhập', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'procurement', '(n) việc thu mua, mua sắm', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'implement', '(v) triển khai, thực hiện', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'comply with', '(v) tuân thủ', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'regulation', '(n) quy định', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'personnel', '(n) nhân sự, toàn bộ nhân viên', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'promotion', '(n) sự thăng chức', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'reimburse', '(v) hoàn trả chi phí', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'renovation', '(n) việc cải tạo, sửa chữa', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'facility', '(n) cơ sở vật chất', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'outstanding', '(adj) xuất sắc, nổi bật', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'demonstrate', '(v) trình diễn, chứng minh', NULL, id FROM decks
WHERE title = 'TOEIC 700'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: TOEIC 800+ (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'TOEIC 800+', 'Từ vựng nâng cao về quản trị, tài chính và pháp lý cho mục tiêu TOEIC 800 trở lên.', 'TOEIC', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'acquisition', '(n) sự mua lại doanh nghiệp', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'liability', '(n) nghĩa vụ pháp lý, khoản nợ phải trả', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'fiscal year', '(n) năm tài chính', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'stakeholder', '(n) bên liên quan', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'leverage', '(v) tận dụng lợi thế', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'streamline', '(v) tinh giản để hiệu quả hơn', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'feasibility', '(n) tính khả thi', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'forecast', '(v) dự báo', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'mandatory', '(adj) bắt buộc', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'discretion', '(n) quyền tự quyết, sự thận trọng', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'undertake', '(v) đảm nhận', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'contingency', '(n) phương án dự phòng', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'depreciation', '(n) sự khấu hao', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'incentive', '(n) sự khuyến khích, ưu đãi', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'compliance', '(n) sự tuân thủ', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'consolidate', '(v) hợp nhất, củng cố', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'entrepreneur', '(n) doanh nhân khởi nghiệp', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ambiguous', '(adj) mơ hồ, không rõ ràng', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'preliminary', '(adj) sơ bộ', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'expedite', '(v) xúc tiến, đẩy nhanh', NULL, id FROM decks
WHERE title = 'TOEIC 800+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: IELTS 5.0 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'IELTS 5.0', 'Từ vựng nền tảng cho các chủ đề quen thuộc trong IELTS, mục tiêu band 5.0.', 'IELTS', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'accommodation', '(n) chỗ ở', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'transport', '(n) giao thông, phương tiện đi lại', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'neighbourhood', '(n) khu phố, vùng lân cận', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'hobby', '(n) sở thích', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'routine', '(n) thói quen hằng ngày', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'climate', '(n) khí hậu', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'advantage', '(n) lợi thế, ưu điểm', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'disadvantage', '(n) bất lợi, nhược điểm', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'improve', '(v) cải thiện', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'increase', '(v) tăng lên', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'decrease', '(v) giảm xuống', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'opinion', '(n) ý kiến, quan điểm', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'education', '(n) giáo dục', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'salary', '(n) tiền lương', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'tourist', '(n) khách du lịch', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'crowded', '(adj) đông đúc', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'convenient', '(adj) thuận tiện', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'affordable', '(adj) giá phải chăng', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'popular', '(adj) phổ biến, được ưa chuộng', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'recommend', '(v) giới thiệu, đề xuất', NULL, id FROM decks
WHERE title = 'IELTS 5.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: IELTS 6.0 (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'IELTS 6.0', 'Từ vựng học thuật thông dụng cho Writing và Speaking, mục tiêu band 6.0.', 'IELTS', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'significant', '(adj) đáng kể, quan trọng', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'impact', '(n) sự tác động, ảnh hưởng', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'awareness', '(n) nhận thức', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'contribute', '(v) đóng góp', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'issue', '(n) vấn đề được bàn luận', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'reduce', '(v) làm giảm bớt', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'encourage', '(v) khuyến khích', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'lifestyle', '(n) lối sống', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'obesity', '(n) béo phì', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'unemployment', '(n) tình trạng thất nghiệp', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'crime rate', '(n) tỷ lệ tội phạm', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'public transport', '(n) phương tiện công cộng', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'government', '(n) chính phủ', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'regulate', '(v) quản lý bằng quy định', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'tuition fee', '(n) học phí', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'access', '(n) quyền hoặc khả năng tiếp cận', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'independent', '(adj) độc lập', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'maintain', '(v) duy trì', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'flexible', '(adj) linh hoạt', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'priority', '(n) sự ưu tiên', NULL, id FROM decks
WHERE title = 'IELTS 6.0'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: IELTS 7.0+ (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'IELTS 7.0+', 'Từ vựng học thuật nâng cao để đạt điểm Lexical Resource cao, mục tiêu band 7.0 trở lên.', 'IELTS', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'mitigate', '(v) giảm nhẹ mức độ nghiêm trọng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'exacerbate', '(v) làm trầm trọng thêm', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'detrimental', '(adj) có hại', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'inevitable', '(adj) không thể tránh khỏi', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'prevalent', '(adj) phổ biến, thịnh hành', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'undermine', '(v) làm suy yếu dần', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'advocate', '(v) ủng hộ, tán thành', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'scrutinise', '(v) xem xét kỹ lưỡng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'proliferation', '(n) sự gia tăng nhanh chóng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'disparity', '(n) sự chênh lệch', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'paramount', '(adj) tối quan trọng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'pertinent', '(adj) thích đáng, liên quan trực tiếp', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'contentious', '(adj) gây tranh cãi', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ubiquitous', '(adj) có mặt ở khắp nơi', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'tangible', '(adj) hữu hình, rõ ràng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'underlying', '(adj) tiềm ẩn, cốt lõi', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'curb', '(v) kiềm chế, hạn chế', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'foster', '(v) thúc đẩy, nuôi dưỡng', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'commendable', '(adj) đáng khen ngợi', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ramification', '(n) hệ quả phức tạp phát sinh', NULL, id FROM decks
WHERE title = 'IELTS 7.0+'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Tiếng Anh giao tiếp (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Tiếng Anh giao tiếp', 'Những câu giao tiếp thông dụng trong đời sống hằng ngày.', 'Giao tiếp', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'How are you doing?', 'Bạn dạo này thế nào?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Nice to meet you.', 'Rất vui được gặp bạn.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'See you later.', 'Hẹn gặp lại sau.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Could you say that again?', 'Bạn có thể nhắc lại được không?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'I didn''t catch that.', 'Tôi chưa nghe rõ.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'What do you mean?', 'Ý bạn là gì?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Excuse me.', 'Xin lỗi (khi muốn gây chú ý hoặc xin đi qua).', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'I''m sorry to hear that.', 'Tôi rất tiếc khi nghe điều đó.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'No problem.', 'Không sao đâu.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Take your time.', 'Cứ từ từ, đừng vội.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Let me think about it.', 'Để tôi suy nghĩ đã.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'It depends.', 'Còn tùy.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'I''m looking forward to it.', 'Tôi rất mong chờ điều đó.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Could you give me a hand?', 'Bạn giúp tôi một tay được không?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'How much is this?', 'Cái này giá bao nhiêu?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Can I have the bill, please?', 'Cho tôi xin hóa đơn thanh toán.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Could you tell me the way to the station?', 'Bạn chỉ giúp tôi đường đến nhà ga được không?', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'I''m just looking, thanks.', 'Tôi chỉ xem thôi, cảm ơn.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'That sounds great!', 'Nghe tuyệt đấy!', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'Keep in touch.', 'Giữ liên lạc nhé.', NULL, id FROM decks
WHERE title = 'Tiếng Anh giao tiếp'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Tiếng Anh cơ bản (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Tiếng Anh cơ bản', 'Những từ cơ bản nhất cho người mới bắt đầu học tiếng Anh.', 'Cơ bản', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'water', '(n) nước', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'house', '(n) ngôi nhà', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'friend', '(n) bạn bè', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'school', '(n) trường học', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'book', '(n) quyển sách', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'happy', '(adj) vui vẻ, hạnh phúc', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sad', '(adj) buồn', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'big', '(adj) to, lớn', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'small', '(adj) nhỏ', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'eat', '(v) ăn', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'drink', '(v) uống', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sleep', '(v) ngủ', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'run', '(v) chạy', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'walk', '(v) đi bộ', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'today', '(adv) hôm nay', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'tomorrow', '(adv) ngày mai', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'always', '(adv) luôn luôn', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'never', '(adv) không bao giờ', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'because', '(conj) bởi vì', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'beautiful', '(adj) xinh đẹp', NULL, id FROM decks
WHERE title = 'Tiếng Anh cơ bản'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Từ vựng tiếng Anh trong nhà (20 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Từ vựng tiếng Anh trong nhà', 'Tên gọi các phòng, đồ đạc và thiết bị thường gặp trong ngôi nhà.', 'Đời sống', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'living room', '(n) phòng khách', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'bedroom', '(n) phòng ngủ', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'kitchen', '(n) nhà bếp', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'bathroom', '(n) phòng tắm', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sofa', '(n) ghế sofa', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'wardrobe', '(n) tủ quần áo', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'curtain', '(n) rèm cửa', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'refrigerator', '(n) tủ lạnh', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'microwave', '(n) lò vi sóng', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'washing machine', '(n) máy giặt', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'pillow', '(n) cái gối', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'blanket', '(n) cái chăn', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'mirror', '(n) cái gương', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'shelf', '(n) kệ, giá để đồ', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'stairs', '(n) cầu thang', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ceiling', '(n) trần nhà', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'floor', '(n) sàn nhà', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'door handle', '(n) tay nắm cửa', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'light switch', '(n) công tắc đèn', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'vacuum cleaner', '(n) máy hút bụi', NULL, id FROM decks
WHERE title = 'Từ vựng tiếng Anh trong nhà'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Gia đình và họ hàng (16 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Gia đình và họ hàng', 'Từ vựng về các thành viên trong gia đình và quan hệ họ hàng.', 'Đời sống', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'grandparents', '(n) ông bà', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'uncle', '(n) chú, bác, cậu (nam họ hàng thế hệ cha mẹ)', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'aunt', '(n) cô, dì, thím, mợ (nữ họ hàng thế hệ cha mẹ)', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'cousin', '(n) anh chị em họ', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'nephew', '(n) cháu trai (con của anh chị em)', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'niece', '(n) cháu gái (con của anh chị em)', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sibling', '(n) anh chị em ruột', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'stepfather', '(n) cha dượng', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'mother-in-law', '(n) mẹ chồng hoặc mẹ vợ', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'twins', '(n) cặp song sinh', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'relative', '(n) họ hàng', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'spouse', '(n) vợ hoặc chồng', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ancestor', '(n) tổ tiên', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'only child', '(n) con một', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'adopt', '(v) nhận nuôi', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'raise', '(v) nuôi nấng, nuôi dạy', NULL, id FROM decks
WHERE title = 'Gia đình và họ hàng'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Đồ ăn và thức uống (18 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Đồ ăn và thức uống', 'Từ vựng về nguyên liệu, hương vị và cách nấu ăn.', 'Đời sống', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'ingredient', '(n) nguyên liệu', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'recipe', '(n) công thức nấu ăn', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'dessert', '(n) món tráng miệng', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'beverage', '(n) đồ uống', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'vegetarian', '(n) người ăn chay', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'spicy', '(adj) cay', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sour', '(adj) chua', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'bitter', '(adj) đắng', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'sweet', '(adj) ngọt', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'salty', '(adj) mặn', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'fry', '(v) chiên, rán', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'boil', '(v) luộc, đun sôi', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'grill', '(v) nướng trên vỉ', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'steam', '(v) hấp', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'chop', '(v) chặt, thái nhỏ', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'menu', '(n) thực đơn', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'appetizer', '(n) món khai vị', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'leftovers', '(n) thức ăn thừa', NULL, id FROM decks
WHERE title = 'Đồ ăn và thức uống'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');

-- Deck: Công nghệ thông tin (18 cards)
INSERT INTO decks (title, description, category, creator_id, created_at, is_public)
SELECT 'Công nghệ thông tin', 'Từ vựng cơ bản về máy tính, mạng và phần mềm.', 'Công nghệ', id, now(), TRUE
FROM users WHERE username = 'quizlet-official';
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'software', '(n) phần mềm', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'hardware', '(n) phần cứng', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'database', '(n) cơ sở dữ liệu', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'network', '(n) mạng máy tính', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'server', '(n) máy chủ', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'password', '(n) mật khẩu', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'download', '(v) tải xuống', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'upload', '(v) tải lên', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'install', '(v) cài đặt', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'update', '(v) cập nhật', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'backup', '(n) bản sao lưu', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'browser', '(n) trình duyệt web', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'bug', '(n) lỗi phần mềm', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'algorithm', '(n) thuật toán', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'encryption', '(n) sự mã hóa', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'firewall', '(n) tường lửa', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'cloud storage', '(n) lưu trữ đám mây', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
INSERT INTO cards (term, definition, hint, deck_id)
SELECT 'application', '(n) ứng dụng', NULL, id FROM decks
WHERE title = 'Công nghệ thông tin'
  AND creator_id = (SELECT id FROM users WHERE username = 'quizlet-official');
