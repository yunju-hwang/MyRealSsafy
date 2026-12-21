-- Classify clearly named cultural facilities. Preserve existing classifications.
UPDATE attractions
SET indoor_type = 'INDOOR'
WHERE indoor_type = 'UNKNOWN'
  AND is_active = TRUE
  AND type_id = 14
  AND REGEXP_LIKE(TRIM(title), '(박물관|미술관)$')
  AND NOT REGEXP_LIKE(title, '야외|노천|옥외|야외전시|산책|정원|공원|분관예정');
