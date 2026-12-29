-- Employee codes are unique per organisation, not globally.
-- Keep UKrjtb5g28wrr66e1ahum8doax6 (organisation_id, employee_code).
ALTER TABLE tbl_employee
DROP INDEX UKg5tdivpg5bskiig58b78kfqcx;
