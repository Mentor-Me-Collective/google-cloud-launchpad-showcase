-- Run AFTER creating these 20 sign-ins in Authentication > Users (same emails).
-- The admin row (admin@example.org) is skipped: the app's rules only have listers and approvers.
select public.link_profile('lister.s01@example.org', 'Maria Alvarez', 'S01', 'lister');
select public.link_profile('approver.s01@example.org', 'Grace Lindqvist', 'S01', 'approver');
select public.link_profile('lister.s02@example.org', 'Daniel Okafor', 'S02', 'lister');
select public.link_profile('approver.s02@example.org', 'Omar Haddad', 'S02', 'approver');
select public.link_profile('lister.s03@example.org', 'Priya Raman', 'S03', 'lister');
select public.link_profile('approver.s03@example.org', 'Nina Petrova', 'S03', 'approver');
select public.link_profile('lister.s04@example.org', 'Tom Whitfield', 'S04', 'lister');
select public.link_profile('approver.s04@example.org', 'Caleb Foster', 'S04', 'approver');
select public.link_profile('lister.s05@example.org', 'Lena Novak', 'S05', 'lister');
select public.link_profile('approver.s05@example.org', 'Yuki Tanaka', 'S05', 'approver');
select public.link_profile('lister.s06@example.org', 'Marcus Bell', 'S06', 'lister');
select public.link_profile('approver.s06@example.org', 'Rosa Delgado', 'S06', 'approver');
select public.link_profile('lister.s07@example.org', 'Aisha Karim', 'S07', 'lister');
select public.link_profile('approver.s07@example.org', 'Ethan Brooks', 'S07', 'approver');
select public.link_profile('lister.s08@example.org', 'Ben Hartley', 'S08', 'lister');
select public.link_profile('approver.s08@example.org', 'Hannah Weiss', 'S08', 'approver');
select public.link_profile('lister.s09@example.org', 'Sofia Marino', 'S09', 'lister');
select public.link_profile('approver.s09@example.org', 'Kofi Mensah', 'S09', 'approver');
select public.link_profile('lister.s10@example.org', 'Jonah Reyes', 'S10', 'lister');
select public.link_profile('approver.s10@example.org', 'Isla Murray', 'S10', 'approver');
