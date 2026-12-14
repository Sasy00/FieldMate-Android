// Impostazioni dei test: database separato (fieldmate_test), che viene cancellato e ricreato prima dei test.
require('dotenv').config({ quiet: true });

process.env.DATABASE_URL = process.env.TEST_DATABASE_URL || 'postgresql://fieldmate:fieldmate@localhost:5433/fieldmate_test';
process.env.JWT_SECRET = 'segreto-dei-test';
