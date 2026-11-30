--alga
SELECT
    SUM(CAST(REPLACE(REPLACE(summa, ' ', ''), ',', '.') AS NUMERIC)) AS total_sum
FROM records
WHERE information ILIKE '%alga%'
  AND summa NOT IN ('+', '', '-');

--Izmaksa
SELECT
    information,
    SUM(CAST(REPLACE(summa, ',', '.') AS NUMERIC)) AS total_sum
FROM records
WHERE information ILIKE '%naudas%' AND  summa NOT IN ('+', '', '-')
GROUP BY information;

--Armands
SELECT
    sanemejs,
    SUM(CAST(REPLACE(summa, ',', '.') AS NUMERIC)) AS total_sum
FROM records
WHERE sanemejs ILIKE '%armands%'
GROUP BY sanemejs;

--pavels
SELECT
    sanemejs,
    SUM(CAST(REPLACE(summa, ',', '.') AS NUMERIC)) AS total_sum
FROM records
WHERE sanemejs ILIKE '%pavels%'
GROUP BY sanemejs;

--jelena
SELECT
    sanemejs,
    SUM(CAST(REPLACE(summa, ',', '.') AS NUMERIC)) AS total_sum
FROM records
WHERE sanemejs ILIKE '%jeļena%'
   OR sanemejs ILIKE '%jelena%'
GROUP BY sanemejs;

UPDATE records
SET amount = CAST(REPLACE(REPLACE(summa, ',', '.'), ' ', '') AS NUMERIC)
WHERE REPLACE(REPLACE(summa, ',', '.'), ' ', '') ~ '^[+-]?[0-9]+(\.[0-9]+)?$';

--alga
SELECT
    SUM(amount)
FROM records
WHERE information ILIKE '%CKO-BEST%'
  AND summa NOT IN ('+', '', '-');


SELECT
    SUM(amount)
FROM records
WHERE information ILIKE '%game%'