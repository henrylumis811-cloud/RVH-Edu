-- School directory metadata is kept separate from workspaces so that
-- workspace identity and membership remain the tenancy boundary.
CREATE TABLE school_profiles (
  workspace_id UUID PRIMARY KEY REFERENCES workspaces(id) ON DELETE CASCADE,
  school_code TEXT NOT NULL UNIQUE,
  school_type TEXT NOT NULL CHECK (school_type IN ('primary','secondary','mixed','other')),
  district TEXT,
  subcounty TEXT,
  address TEXT,
  phone_e164 TEXT,
  contact_email TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (school_code = upper(school_code)),
  CHECK (contact_email IS NULL OR length(contact_email) <= 254)
);
CREATE INDEX school_profiles_district_idx ON school_profiles(district, school_type);
