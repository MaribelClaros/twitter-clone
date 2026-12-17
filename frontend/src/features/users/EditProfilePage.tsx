import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { showServerErrors } from '../../components/forms/serverErrors'
import { Button } from '../../components/ui/Button'
import { FormAlert } from '../../components/ui/FormAlert'
import { TextAreaField } from '../../components/ui/TextAreaField'
import { TextField } from '../../components/ui/TextField'
import type { CurrentUser } from '../auth/api'
import { currentUserKey, useCurrentUser } from '../auth/session'
import { tweetListsKey } from '../tweets/cache'
import { updateProfile, type ProfileChanges } from './api'
import { profileKey } from './cache'
import { BIO_MAX_LENGTH, codePoints, profileSchema, type ProfileForm } from './schemas'

const LABELS = { displayName: 'Display name', bio: 'Bio' }

export function EditProfilePage() {
  const { data: me } = useCurrentUser()
  // The page sits behind RequireAuth, so there is always a user here
  return me ? <EditProfileForm me={me} /> : null
}

function EditProfileForm({ me }: { me: CurrentUser }) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [formError, setFormError] = useState<string>()
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors, isDirty },
  } = useForm<ProfileForm>({
    resolver: zodResolver(profileSchema),
    defaultValues: { displayName: me.displayName, bio: me.bio },
  })
  const save = useMutation({
    mutationFn: (changes: ProfileChanges) => updateProfile(me.username, changes),
    onSuccess: (profile) => {
      queryClient.setQueryData(profileKey(profile.username), profile)
      queryClient.setQueryData<CurrentUser>(currentUserKey, (cached) =>
        cached === undefined || cached === null
          ? cached
          : { ...cached, displayName: profile.displayName, bio: profile.bio },
      )
      // Tweets carry the author's display name, so cached ones show the old one
      void queryClient.invalidateQueries({ queryKey: tweetListsKey })
      void navigate(`/u/${profile.username}`)
    },
  })

  const onSubmit = handleSubmit((form) => {
    setFormError(undefined)
    save.mutate(form, {
      onError: (error) => setFormError(showServerErrors(error, setError, LABELS)),
    })
  })

  const bio = useWatch({ control, name: 'bio' })
  const bioLeft = BIO_MAX_LENGTH - codePoints(bio.trim())

  return (
    <>
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur">
        <h1 className="text-xl font-bold text-slate-900">Edit profile</h1>
      </header>
      <form onSubmit={onSubmit} noValidate className="space-y-4 px-4 py-4">
        {formError && <FormAlert message={formError} />}
        <TextField
          label="Display name"
          autoComplete="name"
          error={errors.displayName?.message}
          {...register('displayName')}
        />
        <TextAreaField
          label="Bio"
          rows={3}
          error={errors.bio?.message}
          hint={`${bioLeft} characters left`}
          {...register('bio')}
        />
        <div className="flex justify-end gap-3">
          <Button variant="secondary" onClick={() => navigate(`/u/${me.username}`)}>
            Cancel
          </Button>
          <Button type="submit" disabled={!isDirty || save.isPending}>
            {save.isPending ? 'Saving…' : 'Save'}
          </Button>
        </div>
      </form>
    </>
  )
}
