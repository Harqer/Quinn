import { describe, it, expect } from 'vitest'
import {
  runWorkerCycle,
  titleFromPrompt,
  type WorkerPorts,
  type ClaimedJob,
} from './worker-core'

const JOB: ClaimedJob = {
  id: '00000000-0000-0000-0000-00000000j0b1',
  userId: '00000000-0000-0000-0000-00000000u53r',
  prompt: '  dreamy synthwave with rain  ',
  imagePath: 'aW1hZ2U=',
}

const BYTES = new Uint8Array([1, 2, 3])
const UNIQUE_VIOLATION = Object.assign(new Error('duplicate key'), { code: '23505' })

function withFailingStep(step: 'generateAudio' | 'uploadAudio' | 'insertTrack', error: Error): Partial<WorkerPorts> {
  return {
    ...(step === 'generateAudio' && { generateAudio: async () => { throw error } }),
    ...(step === 'uploadAudio' && { uploadAudio: async () => { throw error } }),
    ...(step === 'insertTrack' && { insertTrack: async () => { throw error } }),
  }
}

function harness(overrides: Partial<WorkerPorts> = {}, claimed: ClaimedJob | null = JOB) {
  const calls: Array<[name: string, args: unknown]> = []
  const track =
    <N extends keyof WorkerPorts & string>(name: N, fn: WorkerPorts[N]) =>
    (...args: Parameters<WorkerPorts[N]>): ReturnType<WorkerPorts[N]> => {
      calls.push([name, args.length === 1 ? args[0] : args])
      return (fn as (...a: unknown[]) => ReturnType<WorkerPorts[N]>)(...args)
    }

  const ports: WorkerPorts = {
    claimJob: track('claimJob', overrides.claimJob ?? (async () => claimed)),
    generateAudio: track('generateAudio', overrides.generateAudio ?? (async () => BYTES)),
    uploadAudio: track(
      'uploadAudio',
      overrides.uploadAudio ??
        (async () => ({
          storagePath: `tracks/${JOB.userId}/${JOB.id}.wav`,
          audioUrl: 'https://signed.example/audio.wav',
        })),
    ),
    insertTrack: track('insertTrack', overrides.insertTrack ?? (async () => 'track-new')),
    findExistingTrackByJob: track(
      'findExistingTrackByJob',
      overrides.findExistingTrackByJob ?? (async () => 'track-existing'),
    ),
    completeJob: track('completeJob', overrides.completeJob ?? (async () => {})),
    failJob: track('failJob', overrides.failJob ?? (async () => {})),
  }
  return { ports, calls }
}

describe('runWorkerCycle', () => {
  it('does nothing when no job can be claimed', async () => {
    const { ports, calls } = harness({}, null)

    const result = await runWorkerCycle(ports, 'w1')

    expect(result).toEqual({ claimed: false })
    expect(calls.map(([name]) => name)).toEqual(['claimJob'])
  })

  it('completes claimed jobs through the full pipeline in order', async () => {
    const { ports, calls } = harness()

    const result = await runWorkerCycle(ports, 'w1')

    expect(result).toEqual({
      claimed: true,
      outcome: 'completed',
      jobId: JOB.id,
      trackId: 'track-new',
    })
    expect(calls.map(([name]) => name)).toEqual([
      'claimJob',
      'generateAudio',
      'uploadAudio',
      'insertTrack',
      'completeJob',
    ])
    expect(calls[1][1]).toMatchObject({ prompt: 'dreamy synthwave with rain', imageBase64: 'aW1hZ2U=' })
    expect(calls[2][1]).toMatchObject({ storagePath: `tracks/${JOB.userId}/${JOB.id}.wav` })
    expect(calls[3][1]).toMatchObject({
      jobId: JOB.id,
      ownerId: JOB.userId,
      title: 'dreamy synthwave with rain'.slice(0, 30),
      audioUrl: 'https://signed.example/audio.wav',
    })
    expect(calls[4][1]).toEqual([JOB.id, 'track-new'])
  })

  it('omits image input when the job has no stored image', async () => {
    const { ports, calls } = harness({
      claimJob: async () => ({ ...JOB, imagePath: '  ' }),
    })

    await runWorkerCycle(ports, 'w1')

    expect(calls.find(([name]) => name === 'generateAudio')?.[1])
      .toMatchObject({ imageBase64: undefined })
  })

  it('marks the job failed when any pipeline step throws', async () => {
    const steps: Array<[failingPort: keyof WorkerPorts, injectedError: Error]> = [
      ['generateAudio', new Error('provider exploded')],
      ['uploadAudio', new Error('bucket offline')],
      ['insertTrack', new Error('row rejected')],
    ]

    for (const [failingPort, error] of steps) {
      const { ports, calls } = harness(withFailingStep(failingPort, error))

      const result = await runWorkerCycle(ports, 'w1')

      expect(result, failingPort).toEqual({
        claimed: true,
        outcome: 'failed',
        jobId: JOB.id,
        error: error.message,
      })
      const failedCall = calls.find(([name]) => name === 'failJob')
      expect(failedCall?.[1], failingPort).toEqual([JOB.id, expect.stringMatching(/.+/)])
      expect(calls, failingPort).not.toContainEqual(['completeJob', expect.anything()])
    }
  })

  it('completes an already-inserted track instead of duplicating it on retry', async () => {
    const { ports, calls } = harness({ insertTrack: async () => { throw UNIQUE_VIOLATION } })

    const result = await runWorkerCycle(ports, 'w-retry')

    expect(result).toEqual({
      claimed: true,
      outcome: 'completed',
      jobId: JOB.id,
      trackId: 'track-existing',
    })
    expect(calls.map(([name]) => name)).toEqual([
      'claimJob',
      'generateAudio',
      'uploadAudio',
      'insertTrack',
      'findExistingTrackByJob',
      'completeJob',
    ])
  })

  it('reports an error instead of failing the job when completion itself fails, leaving it leased for retry', async () => {
    const { ports, calls } = harness({ completeJob: async () => { throw new Error('status update lost') } })

    const result = await runWorkerCycle(ports, 'w1')

    expect(result).toEqual({ claimed: true, outcome: 'lease-held-error', jobId: JOB.id })
    expect(calls).not.toContainEqual(['failJob', expect.anything()])
  })
})

describe('titleFromPrompt', () => {
  it.each([
    ['hello world', 'hello world'],
    ['x'.repeat(40), 'x'.repeat(30)],
  ])('trims %j to at most 30 chars', (input, expected) => {
    expect(titleFromPrompt(input)).toBe(expected)
  })
})
