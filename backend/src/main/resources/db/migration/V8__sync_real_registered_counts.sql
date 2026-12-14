-- ============================================================================
-- V8: Đồng bộ chính xác cột dbo.events.registered_count theo số lượng bản ghi
-- đăng ký thực tế (status <> 'CANCELLED' và deleted_at IS NULL) trong dbo.registrations.
-- Loại bỏ hoàn toàn các số liệu ảo từ seed ban đầu (92, 100, 185, 50, 188, 210, 45).
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

UPDATE e
SET e.registered_count = ISNULL(r.real_count, 0),
    e.updated_at = SYSUTCDATETIME()
FROM dbo.events e
LEFT JOIN (
    SELECT event_id, COUNT(*) AS real_count
    FROM dbo.registrations
    WHERE deleted_at IS NULL
      AND status <> N'CANCELLED'
    GROUP BY event_id
) r ON r.event_id = e.id;
GO
