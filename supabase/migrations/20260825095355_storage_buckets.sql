-- Create the storage bucket for generative media
insert into storage.buckets (id, name, public)
values ('media', 'media', true)
on conflict (id) do nothing;

-- Set up storage policies to allow public read access
create policy "Media objects are publicly accessible."
  on storage.objects for select
  using ( bucket_id = 'media' );

-- Allow authenticated users to insert objects
create policy "Users can upload media."
  on storage.objects for insert
  with check ( bucket_id = 'media' and auth.role() = 'authenticated' );

-- Allow users to update/delete their own objects
create policy "Users can update their own media."
  on storage.objects for update
  using ( bucket_id = 'media' and auth.uid() = owner );

create policy "Users can delete their own media."
  on storage.objects for delete
  using ( bucket_id = 'media' and auth.uid() = owner );
