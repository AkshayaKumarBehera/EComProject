-- Give the templates something to describe, and let a page choose one.
--
-- page_template and template_slot have existed since V1 and are read by nothing.
-- Every page was created on the one seeded 'content-page' template and every
-- component went into a slot literally named 'main', because the writer
-- hard-coded it. A template that constrains nothing is a table, not a template:
-- an author could put a component in a slot that does not exist, and it would
-- save cleanly and then never render.

-- A landing page is the case the single-slot template cannot express: a hero
-- above, a grid below, and a footer band that only takes banners.
INSERT INTO page_template (code, name) VALUES
    ('landing-page', 'Landing page')
ON CONFLICT (code) DO NOTHING;

INSERT INTO template_slot (template_id, slot_code, position, allowed_component_types)
SELECT t.id, s.slot_code, s.position, s.allowed
  FROM page_template t
  JOIN (VALUES
      ('hero',        0, ARRAY['hero','banner']),
      ('main',        1, NULL::TEXT[]),
      ('footer-band', 2, ARRAY['banner'])
  ) AS s(slot_code, position, allowed) ON TRUE
 WHERE t.code = 'landing-page'
ON CONFLICT (template_id, slot_code) DO NOTHING;

-- The content page keeps its single unconstrained slot: it is the template for
-- pages that are simply a body, and narrowing it now would invalidate pages
-- already authored against it.

-- Which template a page uses is an authoring decision, so it needs to be
-- selectable rather than always the first one the writer happened to find.
CREATE INDEX IF NOT EXISTS idx_cms_page_template ON cms_page (template_id);
