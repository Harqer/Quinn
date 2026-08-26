import React from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi } from 'vitest';
import { Button } from './Button'; // Assuming it's a named export, if it fails I'll check the source

describe('Button', () => {
  it('wires clicks to the provided onClick handler', async () => {
    const user = userEvent.setup();
    const handleClick = vi.fn();
    
    // Testing functional wiring 
    render(<Button onClick={handleClick}>Click Me</Button>);
    
    const button = screen.getByText('Click Me');
    await user.click(button);
    
    expect(handleClick).toHaveBeenCalledTimes(1);
  });
});
