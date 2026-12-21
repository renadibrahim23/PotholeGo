-- Volunteer module: brings the team's existing tables in line with the volunteer code.
-- Run once in Supabase: SQL Editor -> paste -> Run. Safe to run twice.

-- 1) volunteers: the code stores a phone and a sign-up date
--    (total_hours stays; the code calculates hours from volunteer_hours)
ALTER TABLE public.volunteers
    ADD COLUMN IF NOT EXISTS phone varchar(30),
    ADD COLUMN IF NOT EXISTS registered_at date NOT NULL DEFAULT CURRENT_DATE;

-- 2) volunteer_hours: hours can belong to a volunteer task, and have a work date
--    (report_id / event_id stay for the other modules)
ALTER TABLE public.volunteer_hours
    ADD COLUMN IF NOT EXISTS task_id integer REFERENCES public.volunteer_tasks(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS work_date date NOT NULL DEFAULT CURRENT_DATE;

-- 3) removing a volunteer also removes their skills and task assignments
ALTER TABLE public.volunteer_skills
    DROP CONSTRAINT IF EXISTS volunteer_skills_volunteer_id_fkey,
    ADD CONSTRAINT volunteer_skills_volunteer_id_fkey
        FOREIGN KEY (volunteer_id) REFERENCES public.volunteers(user_id) ON DELETE CASCADE;

ALTER TABLE public.task_assignments
    DROP CONSTRAINT IF EXISTS task_assignments_volunteer_id_fkey,
    ADD CONSTRAINT task_assignments_volunteer_id_fkey
        FOREIGN KEY (volunteer_id) REFERENCES public.volunteers(user_id) ON DELETE CASCADE;

-- 4) deleting a task also removes its assignments
ALTER TABLE public.task_assignments
    DROP CONSTRAINT IF EXISTS task_assignments_task_id_fkey,
    ADD CONSTRAINT task_assignments_task_id_fkey
        FOREIGN KEY (task_id) REFERENCES public.volunteer_tasks(id) ON DELETE CASCADE;

-- starter skills (skipped if already there)
INSERT INTO public.skills (name) VALUES
    ('Road Repair'), ('Electrical'), ('Construction'),
    ('First Aid'), ('Event Organizing'), ('Driving')
ON CONFLICT (name) DO NOTHING;

-- 5) in-app notifications (the bell): every message sent to a user is also kept here
CREATE TABLE IF NOT EXISTS public.user_notifications (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    integer NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    message    text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    is_read    boolean NOT NULL DEFAULT false
);
CREATE INDEX IF NOT EXISTS user_notifications_user_idx
    ON public.user_notifications (user_id, created_at DESC);

-- ---------------------------------------------------------------
-- Step 6: hours can also belong to a volunteer task
-- (the old rule only allowed hours for a report or an event)
-- ---------------------------------------------------------------
ALTER TABLE public.volunteer_hours DROP CONSTRAINT IF EXISTS volunteer_hours_check;
ALTER TABLE public.volunteer_hours ADD CONSTRAINT volunteer_hours_check
    CHECK (report_id IS NOT NULL OR event_id IS NOT NULL OR task_id IS NOT NULL);

-- ---------------------------------------------------------------
-- Step 7: tasks can belong to an event, and repairs after the
-- database was rebuilt from database/schema.sql (skills were gone,
-- and the delete rules were lost). Safe to run more than once.
-- ---------------------------------------------------------------
ALTER TABLE public.volunteer_tasks
    ADD COLUMN IF NOT EXISTS event_id integer;
ALTER TABLE public.volunteer_tasks DROP CONSTRAINT IF EXISTS volunteer_tasks_event_id_fkey;
ALTER TABLE public.volunteer_tasks ADD CONSTRAINT volunteer_tasks_event_id_fkey
    FOREIGN KEY (event_id) REFERENCES public.events(id) ON DELETE SET NULL;

INSERT INTO public.skills (name) VALUES
    ('Road Repair'), ('Electrical'), ('Construction'),
    ('First Aid'), ('Event Organizing'), ('Driving')
ON CONFLICT (name) DO NOTHING;

ALTER TABLE public.volunteer_skills DROP CONSTRAINT IF EXISTS volunteer_skills_volunteer_id_fkey;
ALTER TABLE public.volunteer_skills ADD CONSTRAINT volunteer_skills_volunteer_id_fkey
    FOREIGN KEY (volunteer_id) REFERENCES public.volunteers(user_id) ON DELETE CASCADE;
ALTER TABLE public.task_assignments DROP CONSTRAINT IF EXISTS task_assignments_volunteer_id_fkey;
ALTER TABLE public.task_assignments ADD CONSTRAINT task_assignments_volunteer_id_fkey
    FOREIGN KEY (volunteer_id) REFERENCES public.volunteers(user_id) ON DELETE CASCADE;
ALTER TABLE public.task_assignments DROP CONSTRAINT IF EXISTS task_assignments_task_id_fkey;
ALTER TABLE public.task_assignments ADD CONSTRAINT task_assignments_task_id_fkey
    FOREIGN KEY (task_id) REFERENCES public.volunteer_tasks(id) ON DELETE CASCADE;
ALTER TABLE public.volunteer_hours DROP CONSTRAINT IF EXISTS volunteer_hours_task_id_fkey;
ALTER TABLE public.volunteer_hours ADD CONSTRAINT volunteer_hours_task_id_fkey
    FOREIGN KEY (task_id) REFERENCES public.volunteer_tasks(id) ON DELETE SET NULL;
ALTER TABLE public.volunteer_hours DROP CONSTRAINT IF EXISTS volunteer_hours_volunteer_id_fkey;
ALTER TABLE public.volunteer_hours ADD CONSTRAINT volunteer_hours_volunteer_id_fkey
    FOREIGN KEY (volunteer_id) REFERENCES public.volunteers(user_id) ON DELETE CASCADE;
