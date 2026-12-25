-- Supabase > SQL Editor me paste karke Run (ek hi baar)
drop policy if exists "relay read" on storage.objects;
drop policy if exists "relay add" on storage.objects;
drop policy if exists "relay change" on storage.objects;
drop policy if exists "relay remove" on storage.objects;
create policy "relay read" on storage.objects for select to anon
  using (bucket_id = 'relay' and (storage.foldername(name))[1] = 'k_a48c5ff504245b6872ed53d9f1ddb46207bfd8d4d17a69b4');
create policy "relay add" on storage.objects for insert to anon
  with check (bucket_id = 'relay' and (storage.foldername(name))[1] = 'k_a48c5ff504245b6872ed53d9f1ddb46207bfd8d4d17a69b4');
create policy "relay change" on storage.objects for update to anon
  using (bucket_id = 'relay' and (storage.foldername(name))[1] = 'k_a48c5ff504245b6872ed53d9f1ddb46207bfd8d4d17a69b4');
create policy "relay remove" on storage.objects for delete to anon
  using (bucket_id = 'relay' and (storage.foldername(name))[1] = 'k_a48c5ff504245b6872ed53d9f1ddb46207bfd8d4d17a69b4');
