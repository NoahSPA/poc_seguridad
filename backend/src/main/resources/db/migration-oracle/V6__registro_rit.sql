CREATE TABLE causa_rit (
    rit VARCHAR2(16) PRIMARY KEY
);

INSERT INTO causa_rit (rit)
SELECT rit FROM causa_publica;

INSERT INTO causa_rit (rit)
SELECT rit FROM causa_restringida;
